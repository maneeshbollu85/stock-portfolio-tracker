package com.stocktracker.scheduler;

import com.stocktracker.repository.PortfolioRepository;
import com.stocktracker.repository.StockRepository;
import com.stocktracker.service.StockApiService;
import com.stocktracker.service.WatchListService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Phase 4: Scheduled jobs to refresh stock prices.
 *
 * <p>Beginner note: Schedulers are best-effort. Even if API calls fail, the app must continue running.
 * The {@link StockApiService} already wraps all API calls in try/catch and logs warnings.
 */
@Component
@RequiredArgsConstructor
public class StockScheduler {

    private static final Logger log = LoggerFactory.getLogger(StockScheduler.class);

    private final StockApiService stockApiService;
    private final PortfolioRepository portfolioRepository;
    private final StockRepository stockRepository;
    private final WatchListService watchListService;

    /**
     * Every hour on weekdays:
     * - Find all unique stock symbols currently held in portfolios
     * - Refresh their prices in the database
     */
    @Scheduled(cron = "0 0 * * * MON-FRI")
    public void refreshOwnedStocksHourly() {
        List<String> symbols = portfolioRepository.findDistinctOwnedStockSymbols();
        if (symbols.isEmpty()) {
            log.info("Hourly refresh: no owned stocks found in portfolios");
            return;
        }

        for (String symbol : symbols) {
            stockApiService.updateStockPrice(symbol);
        }
    }

    /**
     * At 9:30 AM on weekdays (market open):
     * - Refresh ALL stocks in the stocks table (seeded top 10 by default)
     */
    @Scheduled(cron = "0 30 9 * * MON-FRI")
    public void refreshAllStocksAtMarketOpen() {
        List<String> symbols = stockRepository.findAll().stream()
                .map(s -> s.getSymbol())
                .distinct()
                .toList();

        if (symbols.isEmpty()) {
            log.info("Market open refresh: no stocks found in DB");
            return;
        }

        log.info("Market open - refreshing all prices (count={})", symbols.size());
        for (String symbol : symbols) {
            stockApiService.updateStockPrice(symbol);
        }
    }

    /**
     * Phase 7: Watchlist alert checker.
     *
     * <p>Every 10 minutes we check all watchlist rows where alertSent = false. If a stock's
     * current price is >= target price, we send a single email and mark alertSent = true.</p>
     */
    @Scheduled(fixedRate = 600_000) // 10 minutes
    public void checkWatchlistAlerts() {
        watchListService.checkAndTriggerAlerts();
    }
}

