package com.stocktracker.service;

import com.stocktracker.model.dto.StockPriceDTO;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.model.entity.User;
import com.stocktracker.model.entity.WatchList;
import com.stocktracker.repository.StockRepository;
import com.stocktracker.repository.UserRepository;
import com.stocktracker.repository.WatchListRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Watchlist & alerts business logic (Phase 7).
 */
@Service
@RequiredArgsConstructor
public class WatchListService {

    private final WatchListRepository watchListRepository;
    private final UserRepository userRepository;
    private final StockRepository stockRepository;
    private final StockApiService stockApiService;
    private final EmailService emailService;

    @Transactional
    public WatchList addToWatchlist(Long userId, String symbol, BigDecimal targetPrice) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required");
        }
        if (targetPrice == null || targetPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("targetPrice must be > 0");
        }

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        // Ensure Stock exists and has best-known data.
        Stock stock = stockApiService.upsertStockFromApi(normalized);

        WatchList existing = watchListRepository.findByUserIdAndStock_Symbol(userId, normalized).orElse(null);
        if (existing != null) {
            existing.setTargetPrice(targetPrice.setScale(4, RoundingMode.HALF_UP));
            existing.setAlertSent(false);
            return watchListRepository.save(existing);
        }

        WatchList wl = WatchList.builder()
                .user(user)
                .stock(stock)
                .targetPrice(targetPrice.setScale(4, RoundingMode.HALF_UP))
                .alertSent(false)
                .build();

        return watchListRepository.save(wl);
    }

    @Transactional(readOnly = true)
    public List<WatchList> getUserWatchlist(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        return watchListRepository.findByUserId(userId);
    }

    @Transactional
    public void removeFromWatchlist(Long userId, Long watchListId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (watchListId == null) {
            throw new IllegalArgumentException("watchListId is required");
        }

        WatchList wl = watchListRepository.findById(watchListId)
                .orElseThrow(() -> new IllegalArgumentException("Watchlist entry not found"));

        if (wl.getUser() == null || wl.getUser().getId() == null || !wl.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Not allowed");
        }

        watchListRepository.delete(wl);
    }

    /**
     * Scheduler entrypoint:
     * - find all unsent alerts
     * - fetch current prices
     * - send email once when currentPrice >= targetPrice
     */
    @Transactional
    public void checkAndTriggerAlerts() {
        System.out.println("Checking alerts...");
        List<WatchList> pending = watchListRepository.findByAlertSentFalse();
        if (pending.isEmpty()) {
            return;
        }

        for (WatchList wl : pending) {
            try {
                if (wl.getUser() == null || wl.getUser().getEmail() == null || wl.getStock() == null) {
                    continue;
                }

                String symbol = wl.getStock().getSymbol();
                BigDecimal target = wl.getTargetPrice();
                if (symbol == null || symbol.isBlank() || target == null) {
                    continue;
                }

                System.out.println("Stock: " + symbol);

                // Fetch latest price (API -> DB fallback already handled by StockApiService).
                StockPriceDTO quote = stockApiService.getRealTimePrice(symbol);
                BigDecimal current = null;
                if (quote != null && quote.getCurrentPrice() != null) {
                    current = BigDecimal.valueOf(quote.getCurrentPrice());
                } else {
                    // DB fallback for safety
                    current = stockRepository.findBySymbol(symbol.toUpperCase()).map(Stock::getCurrentPrice).orElse(null);
                }

                if (current == null) {
                    continue;
                }

                System.out.println("Current: " + current + " Target: " + target);

                if (current.compareTo(target) >= 0) {
                    emailService.sendAlertEmail(wl.getUser().getEmail(), symbol, current, target);
                    wl.setAlertSent(true);
                    watchListRepository.save(wl);
                }
            } catch (Exception e) {
                // Never let one failing email/API call stop processing all other watchlist items.
                System.out.println("Alert check failed: " + e.getMessage());
            }
        }
    }
}

