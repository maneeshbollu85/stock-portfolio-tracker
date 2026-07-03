package com.stocktracker.service;

import com.stocktracker.model.entity.Portfolio;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.model.enums.TransactionType;
import com.stocktracker.repository.PortfolioRepository;
import com.stocktracker.repository.StockTransactionRepository;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Analytics calculations for Phase 8.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final DashboardService dashboardService;
    private final PortfolioRepository portfolioRepository;
    private final StockTransactionRepository stockTransactionRepository;

    @Transactional(readOnly = true)
    public Optional<Map.Entry<String, BigDecimal>> getBestStock(Long userId) {
        Map<String, BigDecimal> pl = dashboardService.getProfitLossBySymbol(userId);
        return pl.entrySet().stream().max(Map.Entry.comparingByValue());
    }

    @Transactional(readOnly = true)
    public Optional<Map.Entry<String, BigDecimal>> getWorstStock(Long userId) {
        Map<String, BigDecimal> pl = dashboardService.getProfitLossBySymbol(userId);
        return pl.entrySet().stream().min(Map.Entry.comparingByValue());
    }

    /**
     * Calculates win rate as percentage of SELL trades that had positive profit.
     */
    @Transactional(readOnly = true)
    public double calculateWinRate(Long userId) {
        List<StockTransaction> txs = stockTransactionRepository.findHistoryWithStockByUserId(userId);
        if (txs.isEmpty()) return 0.0;

        // For per-sell profit calculation we perform simple FIFO matching per symbol.
        int sellCount = 0;
        int wins = 0;

        // Group by symbol
        Map<String, List<StockTransaction>> bySymbol = txs.stream()
                .sorted((a, b) -> a.getTransactionDate().compareTo(b.getTransactionDate()))
                .collect(Collectors.groupingBy(t -> t.getStock().getSymbol()));

        for (var entry : bySymbol.entrySet()) {
            Deque<BigDecimal> buyLots = new ArrayDeque<>();
            Deque<Integer> buyQty = new ArrayDeque<>();
            for (StockTransaction t : entry.getValue()) {
                if (t.getType() == TransactionType.BUY) {
                    buyLots.addLast(t.getPriceAtTransaction().multiply(BigDecimal.valueOf(t.getQuantity())));
                    buyQty.addLast(t.getQuantity());
                } else if (t.getType() == TransactionType.SELL) {
                    sellCount++;
                    int remaining = t.getQuantity();
                    BigDecimal costBasis = BigDecimal.ZERO;
                    while (remaining > 0 && !buyQty.isEmpty()) {
                        int available = buyQty.peekFirst();
                        if (available <= remaining) {
                            costBasis = costBasis.add(buyLots.pollFirst());
                            buyQty.pollFirst();
                            remaining -= available;
                        } else {
                            // partial consume
                            BigDecimal lot = buyLots.pollFirst();
                            BigDecimal perShare = lot.divide(BigDecimal.valueOf(available), 8, BigDecimal.ROUND_HALF_UP);
                            BigDecimal used = perShare.multiply(BigDecimal.valueOf(remaining));
                            costBasis = costBasis.add(used);
                            int left = available - remaining;
                            buyLots.addFirst(perShare.multiply(BigDecimal.valueOf(left)));
                            buyQty.addFirst(left);
                            remaining = 0;
                        }
                    }
                    BigDecimal proceeds = t.getPriceAtTransaction().multiply(BigDecimal.valueOf(t.getQuantity()));
                    BigDecimal profit = proceeds.subtract(costBasis);
                    if (profit.compareTo(BigDecimal.ZERO) > 0) wins++;
                }
            }
        }

        if (sellCount == 0) return 0.0;
        return (wins * 100.0) / sellCount;
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateRealizedProfit(Long userId) {
        List<StockTransaction> txs = stockTransactionRepository.findHistoryWithStockByUserId(userId).stream()
                .sorted((a, b) -> a.getTransactionDate().compareTo(b.getTransactionDate()))
                .collect(Collectors.toList());

        BigDecimal totalRealized = BigDecimal.ZERO;

        Map<String, List<StockTransaction>> bySymbol = txs.stream().collect(Collectors.groupingBy(t -> t.getStock().getSymbol()));
        for (var entry : bySymbol.entrySet()) {
            Deque<BigDecimal> buyLots = new ArrayDeque<>();
            Deque<Integer> buyQty = new ArrayDeque<>();
            for (StockTransaction t : entry.getValue()) {
                if (t.getType() == TransactionType.BUY) {
                    buyLots.addLast(t.getPriceAtTransaction().multiply(BigDecimal.valueOf(t.getQuantity())));
                    buyQty.addLast(t.getQuantity());
                } else if (t.getType() == TransactionType.SELL) {
                    int remaining = t.getQuantity();
                    BigDecimal costBasis = BigDecimal.ZERO;
                    while (remaining > 0 && !buyQty.isEmpty()) {
                        int available = buyQty.peekFirst();
                        if (available <= remaining) {
                            costBasis = costBasis.add(buyLots.pollFirst());
                            buyQty.pollFirst();
                            remaining -= available;
                        } else {
                            BigDecimal lot = buyLots.pollFirst();
                            BigDecimal perShare = lot.divide(BigDecimal.valueOf(available), 8, BigDecimal.ROUND_HALF_UP);
                            BigDecimal used = perShare.multiply(BigDecimal.valueOf(remaining));
                            costBasis = costBasis.add(used);
                            int left = available - remaining;
                            buyLots.addFirst(perShare.multiply(BigDecimal.valueOf(left)));
                            buyQty.addFirst(left);
                            remaining = 0;
                        }
                    }
                    BigDecimal proceeds = t.getPriceAtTransaction().multiply(BigDecimal.valueOf(t.getQuantity()));
                    BigDecimal profit = proceeds.subtract(costBasis);
                    totalRealized = totalRealized.add(profit);
                }
            }
        }

        return totalRealized;
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateUnrealizedProfit(Long userId) {
        var rows = dashboardService.getPortfolio(userId);
        BigDecimal total = BigDecimal.ZERO;
        for (Portfolio p : rows) {
            BigDecimal invested = p.getTotalInvested() == null ? BigDecimal.ZERO : p.getTotalInvested();
            BigDecimal current = p.getCurrentValue() == null ? BigDecimal.ZERO : p.getCurrentValue();
            total = total.add(current.subtract(invested));
        }
        return total;
    }
}
