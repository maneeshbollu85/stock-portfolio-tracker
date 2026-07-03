package com.stocktracker.service;

import com.stocktracker.exception.InsufficientBalanceException;
import com.stocktracker.exception.InsufficientSharesException;
import com.stocktracker.exception.StockNotFoundException;
import com.stocktracker.model.dto.PortfolioItemDTO;
import com.stocktracker.model.dto.PortfolioSummaryDTO;
import com.stocktracker.model.dto.TradeResultDTO;
import com.stocktracker.model.entity.Portfolio;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.model.entity.User;
import com.stocktracker.model.enums.TransactionType;
import com.stocktracker.repository.PortfolioRepository;
import com.stocktracker.repository.StockRepository;
import com.stocktracker.repository.StockTransactionRepository;
import com.stocktracker.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TradeService {

    private final UserRepository userRepository;
    private final StockRepository stockRepository;
    private final PortfolioRepository portfolioRepository;
    private final StockTransactionRepository stockTransactionRepository;
    private final StockApiService stockApiService;

    @Transactional
    public TradeResultDTO buyStock(Long userId, String symbol, Integer quantity) {
        validateSymbolAndQuantity(symbol, quantity);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);

        // Ensure the stock exists in DB even if it's not part of the seeded list.
        // This prevents wrong/hardcoded symbols and fixes "Unknown Company" / missing price during trades.
        if (!stockRepository.existsBySymbol(normalized)) {
            try {
                stockApiService.upsertStockFromApi(normalized);
            } catch (Exception ignored) {
                // If API fails, we still let the "stock not found" error surface below (clear to the caller).
            }
        }

        Stock stock = stockRepository.findBySymbol(normalized)
                .orElseThrow(() -> new StockNotFoundException("Stock not found: " + normalized));

        BigDecimal price = nvl(stock.getCurrentPrice());
        BigDecimal qty = BigDecimal.valueOf(quantity);
        BigDecimal totalCost = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);

        BigDecimal balance = nvl(user.getVirtualBalance()).setScale(2, RoundingMode.HALF_UP);
        if (balance.compareTo(totalCost) < 0) {
            throw new InsufficientBalanceException("Insufficient balance. Need $" + totalCost + " but have $" + balance);
        }

        user.setVirtualBalance(balance.subtract(totalCost));
        userRepository.save(user);

        StockTransaction tx = StockTransaction.builder()
                .user(user)
                .stock(stock)
                .type(TransactionType.BUY)
                .quantity(quantity)
                .priceAtTransaction(price.setScale(4, RoundingMode.HALF_UP))
                .totalAmount(totalCost)
                .build();
        stockTransactionRepository.save(tx);

        Portfolio portfolio = portfolioRepository.findByUserIdAndStock_Symbol(userId, normalized).orElse(null);
        if (portfolio == null) {
            portfolio = Portfolio.builder()
                    .user(user)
                    .stock(stock)
                    .quantity(quantity)
                    .averageBuyPrice(price.setScale(4, RoundingMode.HALF_UP))
                    .totalInvested(totalCost)
                    .build();
        } else {
            int oldQty = portfolio.getQuantity() == null ? 0 : portfolio.getQuantity();
            BigDecimal oldTotal = nvl(portfolio.getTotalInvested());
            BigDecimal newTotal = oldTotal.add(totalCost);
            int newQty = oldQty + quantity;

            BigDecimal newAvg = newQty == 0
                    ? BigDecimal.ZERO
                    : newTotal.divide(BigDecimal.valueOf(newQty), 4, RoundingMode.HALF_UP);

            portfolio.setQuantity(newQty);
            portfolio.setTotalInvested(newTotal.setScale(2, RoundingMode.HALF_UP));
            portfolio.setAverageBuyPrice(newAvg);
        }

        updatePortfolioMarketFields(portfolio, stock);
        portfolioRepository.save(portfolio);

        return TradeResultDTO.builder()
                .success(true)
                .message("Bought " + quantity + " shares of " + normalized)
                .newBalance(user.getVirtualBalance().doubleValue())
                .stockSymbol(normalized)
                .quantity(quantity)
                .price(price.doubleValue())
                .totalAmount(totalCost.doubleValue())
                .build();
    }

    @Transactional
    public TradeResultDTO sellStock(Long userId, String symbol, Integer quantity) {
        validateSymbolAndQuantity(symbol, quantity);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);
        Portfolio portfolio = portfolioRepository.findByUserIdAndStock_Symbol(userId, normalized)
                .orElseThrow(() -> new InsufficientSharesException("You do not own any shares of " + normalized));

        int owned = portfolio.getQuantity() == null ? 0 : portfolio.getQuantity();
        if (owned < quantity) {
            throw new InsufficientSharesException("Insufficient shares. You own " + owned + " but tried to sell " + quantity);
        }

        if (!stockRepository.existsBySymbol(normalized)) {
            try {
                stockApiService.upsertStockFromApi(normalized);
            } catch (Exception ignored) {
            }
        }
        Stock stock = stockRepository.findBySymbol(normalized)
                .orElseThrow(() -> new StockNotFoundException("Stock not found: " + normalized));

        BigDecimal price = nvl(stock.getCurrentPrice());
        BigDecimal qty = BigDecimal.valueOf(quantity);
        BigDecimal proceeds = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);

        BigDecimal avgBuy = nvl(portfolio.getAverageBuyPrice());
        BigDecimal profitLoss = price.subtract(avgBuy).multiply(qty).setScale(2, RoundingMode.HALF_UP);

        BigDecimal balance = nvl(user.getVirtualBalance()).setScale(2, RoundingMode.HALF_UP);
        user.setVirtualBalance(balance.add(proceeds));
        userRepository.save(user);

        StockTransaction tx = StockTransaction.builder()
                .user(user)
                .stock(stock)
                .type(TransactionType.SELL)
                .quantity(quantity)
                .priceAtTransaction(price.setScale(4, RoundingMode.HALF_UP))
                .totalAmount(proceeds)
                .build();
        stockTransactionRepository.save(tx);

        int newQty = owned - quantity;
        if (newQty <= 0) {
            portfolioRepository.delete(portfolio);
        } else {
            // Reduce invested proportionally (simple average-cost method).
            BigDecimal oldTotal = nvl(portfolio.getTotalInvested());
            BigDecimal remainingInvested = avgBuy.multiply(BigDecimal.valueOf(newQty)).setScale(2, RoundingMode.HALF_UP);
            // If oldTotal was out of sync for any reason, trust avgBuy*qty for remaining.
            portfolio.setQuantity(newQty);
            portfolio.setTotalInvested(remainingInvested);
            updatePortfolioMarketFields(portfolio, stock);
            portfolioRepository.save(portfolio);
        }

        return TradeResultDTO.builder()
                .success(true)
                .message("Sold " + quantity + " shares of " + normalized)
                .newBalance(user.getVirtualBalance().doubleValue())
                .profitLoss(profitLoss.doubleValue())
                .stockSymbol(normalized)
                .quantity(quantity)
                .price(price.doubleValue())
                .totalAmount(proceeds.doubleValue())
                .build();
    }

    @Transactional(readOnly = true)
    public PortfolioSummaryDTO getPortfolioSummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        List<Portfolio> rows = portfolioRepository.findByUserId(userId);

        double totalValue = 0.0;
        double totalInvested = 0.0;
        double totalProfitLoss = 0.0;

        List<PortfolioItemDTO> holdings = rows.stream().map(p -> {
            Stock s = p.getStock();
            double qty = p.getQuantity() == null ? 0 : p.getQuantity();
            double avg = bd(p.getAverageBuyPrice());
            double invested = bd(p.getTotalInvested());
            double currentPrice = s != null ? bd(s.getCurrentPrice()) : 0.0;
            double currentValue = qty * currentPrice;
            double pl = currentValue - invested;
            double plPct = invested <= 0.0 ? 0.0 : (pl / invested) * 100.0;
            double todayChange = (s == null) ? 0.0 : (bd(s.getCurrentPrice()) - bd(s.getPreviousClose()));

            return PortfolioItemDTO.builder()
                    .symbol(s != null ? s.getSymbol() : "")
                    .companyName(s != null ? s.getCompanyName() : "")
                    .quantity((int) qty)
                    .averageBuyPrice(avg)
                    .currentPrice(currentPrice)
                    .currentValue(currentValue)
                    .profitLoss(pl)
                    .profitLossPercent(plPct)
                    .todayChange(todayChange)
                    .build();
        }).toList();

        for (PortfolioItemDTO h : holdings) {
            totalValue += nvlDouble(h.getCurrentValue());
            totalInvested += nvlDouble(h.getCurrentValue()) - nvlDouble(h.getProfitLoss());
            totalProfitLoss += nvlDouble(h.getProfitLoss());
        }

        // Prefer computing invested from sum of invested fields to avoid rounding drift
        totalInvested = rows.stream().mapToDouble(p -> bd(p.getTotalInvested())).sum();
        totalProfitLoss = totalValue - totalInvested;
        double totalProfitLossPercent = totalInvested <= 0.0 ? 0.0 : (totalProfitLoss / totalInvested) * 100.0;

        return PortfolioSummaryDTO.builder()
                .totalValue(totalValue)
                .totalInvested(totalInvested)
                .totalProfitLoss(totalProfitLoss)
                .totalProfitLossPercent(totalProfitLossPercent)
                .availableBalance(bd(user.getVirtualBalance()))
                .holdings(holdings)
                .build();
    }

    @Transactional(readOnly = true)
    public List<StockTransaction> getTransactionHistory(Long userId) {
        return stockTransactionRepository.findHistoryWithStockByUserId(userId);
    }

    private static void validateSymbolAndQuantity(String symbol, Integer quantity) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Symbol is required");
        }
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be >= 1");
        }
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static double bd(BigDecimal v) {
        return v == null ? 0.0 : v.doubleValue();
    }

    private static double nvlDouble(Double v) {
        return v == null ? 0.0 : v;
    }

    private static void updatePortfolioMarketFields(Portfolio p, Stock s) {
        int qty = p.getQuantity() == null ? 0 : p.getQuantity();
        BigDecimal currentPrice = s == null ? BigDecimal.ZERO : nvl(s.getCurrentPrice());
        BigDecimal currentValue = currentPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal invested = nvl(p.getTotalInvested()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pl = currentValue.subtract(invested).setScale(2, RoundingMode.HALF_UP);
        p.setCurrentValue(currentValue);
        p.setProfitLoss(pl);
    }
}

