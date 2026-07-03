package com.stocktracker.service;

import com.stocktracker.model.dto.DashboardSummaryDTO;
import com.stocktracker.model.entity.Portfolio;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.model.entity.StockTransaction;
import com.stocktracker.model.entity.User;
import com.stocktracker.repository.PortfolioRepository;
import com.stocktracker.repository.StockTransactionRepository;
import com.stocktracker.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dashboard read model.
 *
 * <p>This service is intentionally read-only: it aggregates portfolio + transaction data into the
 * exact shape needed by the dashboard page.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private static final int MONEY_SCALE = 2;
    private static final int PCT_SCALE = 2;

    private final UserRepository userRepository;
    private final PortfolioRepository portfolioRepository;
    private final StockTransactionRepository stockTransactionRepository;

    @Transactional(readOnly = true)
    public DashboardSummaryDTO getSummary(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        List<Portfolio> rows = portfolioRepository.findByUserIdWithStock(userId);

        BigDecimal totalValue = BigDecimal.ZERO;
        BigDecimal totalInvested = BigDecimal.ZERO;

        for (Portfolio p : rows) {
            BigDecimal invested = nvl(p.getTotalInvested()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal currentValue = computeCurrentValue(p).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            totalInvested = totalInvested.add(invested);
            totalValue = totalValue.add(currentValue);
        }

        BigDecimal profitLoss = totalValue.subtract(totalInvested).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal profitLossPercent = percent(profitLoss, totalInvested).setScale(PCT_SCALE, RoundingMode.HALF_UP);
        BigDecimal balance = nvl(user.getVirtualBalance()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        return DashboardSummaryDTO.builder()
                .totalValue(totalValue)
                .totalInvested(totalInvested)
                .profitLoss(profitLoss)
                .profitLossPercent(profitLossPercent)
                .balance(balance)
                .build();
    }

    @Transactional(readOnly = true)
    public List<Portfolio> getPortfolio(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        return portfolioRepository.findByUserIdWithStock(userId);
    }

    @Transactional(readOnly = true)
    public List<StockTransaction> getRecentTransactions(Long userId, int limit) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return stockTransactionRepository.findRecentWithStockByUserId(userId, PageRequest.of(0, safeLimit));
    }

    /**
     * Pie chart: allocation by stock (current value per symbol).
     */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> getAllocationBySymbol(Long userId) {
        List<Portfolio> rows = getPortfolio(userId);
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (Portfolio p : rows) {
            Stock s = p.getStock();
            String symbol = s != null && s.getSymbol() != null ? s.getSymbol() : "";
            if (symbol.isBlank()) {
                continue;
            }
            out.put(symbol, computeCurrentValue(p).setScale(MONEY_SCALE, RoundingMode.HALF_UP));
        }
        return out;
    }

    /**
     * Bar chart: unrealized P/L per stock (currentValue - invested).
     */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> getProfitLossBySymbol(Long userId) {
        List<Portfolio> rows = getPortfolio(userId);
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (Portfolio p : rows) {
            Stock s = p.getStock();
            String symbol = s != null && s.getSymbol() != null ? s.getSymbol() : "";
            if (symbol.isBlank()) {
                continue;
            }
            BigDecimal invested = nvl(p.getTotalInvested()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            BigDecimal currentValue = computeCurrentValue(p).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            out.put(symbol, currentValue.subtract(invested).setScale(MONEY_SCALE, RoundingMode.HALF_UP));
        }
        return out;
    }

    /**
     * Line chart data: last 30 days portfolio values.
     *
     * <p>If you don't yet persist daily portfolio snapshots, we generate deterministic mock data
     * around today's current total value. This keeps the UI complete while Phase 7 can add real history.</p>
     */
    @Transactional(readOnly = true)
    public List<BigDecimal> buildMock30DayPortfolioValues(Long userId) {
        DashboardSummaryDTO summary = getSummary(userId);
        BigDecimal today = nvl(summary.getTotalValue()).setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        // Deterministic "wiggle" so the chart looks realistic without being random every refresh.
        // Uses userId as the seed influence.
        BigDecimal base = today.max(BigDecimal.ZERO);
        long seed = userId == null ? 1L : userId;

        List<BigDecimal> values = new ArrayList<>(30);
        for (int i = 29; i >= 0; i--) {
            int dayIndex = 30 - i;
            // Range roughly +/- 2.5% over the period.
            BigDecimal pct = BigDecimal.valueOf(Math.sin((dayIndex + (seed % 7)) / 4.0) * 0.015
                    + Math.cos((dayIndex + (seed % 11)) / 7.0) * 0.010);
            BigDecimal v = base.add(base.multiply(pct)).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
            values.add(v);
        }
        return values;
    }

    @Transactional(readOnly = true)
    public List<String> buildLast30DayLabels() {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        List<String> labels = new ArrayList<>(30);
        for (int i = 29; i >= 0; i--) {
            labels.add(today.minusDays(i).toString());
        }
        return labels;
    }

    private static BigDecimal computeCurrentValue(Portfolio p) {
        if (p == null) {
            return BigDecimal.ZERO;
        }
        int qtyInt = p.getQuantity() == null ? 0 : p.getQuantity();
        BigDecimal qty = BigDecimal.valueOf(qtyInt);
        Stock s = p.getStock();
        BigDecimal currentPrice = (s == null) ? BigDecimal.ZERO : nvl(s.getCurrentPrice());
        return currentPrice.multiply(qty);
    }

    private static BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return numerator
                .divide(denominator, 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}

