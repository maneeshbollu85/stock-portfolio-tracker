/*package com.stocktracker.config;

import com.stocktracker.model.entity.Stock;
import com.stocktracker.repository.StockRepository;
import com.stocktracker.service.StockApiService;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Inserts beginner-friendly seed data on startup.
 *
 * Why this class might "not run" if misconfigured:
 * - It must be a Spring bean (e.g., {@link Component}) in a package scanned by {@code @SpringBootApplication}.
 * - Using {@link CommandLineRunner} ensures it runs once after the app context starts.
 */
//@Component
/*@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final StockRepository stockRepository;
    private final StockApiService stockApiService;

    @Override
    public void run(String... args) {
        List<SeedStock> seeds = List.of(
                new SeedStock("AAPL", "Apple Inc.", "182.50"),
                new SeedStock("MSFT", "Microsoft Corp.", "415.20"),
                new SeedStock("GOOGL", "Alphabet Inc.", "175.80"),
                new SeedStock("AMZN", "Amazon.com Inc.", "225.40"),
                new SeedStock("TSLA", "Tesla Inc.", "177.90"),
                new SeedStock("META", "Meta Platforms", "590.30"),
                new SeedStock("NVDA", "NVIDIA Corp.", "950.20"),
                new SeedStock("NFLX", "Netflix Inc.", "895.10"),
                new SeedStock("AMD", "Advanced Micro Devices", "178.60"),
                new SeedStock("JPM", "JPMorgan Chase", "235.70")
        );

        int inserted = 0;

        for (SeedStock s : seeds) {
            // existsBySymbol() prevents duplicates if you restart the app.
            if (stockRepository.existsBySymbol(s.symbol)) {
                continue;
            }

            BigDecimal price = new BigDecimal(s.currentPrice);

            Stock stock = Stock.builder()
                    .symbol(s.symbol)
                    .companyName(s.companyName)
                    .currentPrice(price)
                    .previousClose(price)
                    .build();

            stockRepository.save(stock);
            inserted++;
        }

        long total = stockRepository.count();
        log.info("Seeded stocks. inserted={}, total_in_db={}", inserted, total);

        // Phase 4 Task 9: After seeding, try to fetch real prices and update the DB.
        // If Alpha Vantage is rate-limited (free tier), we keep seeded defaults and just log a warning.
        for (SeedStock s : seeds) {
            try {
                stockApiService.updateStockPrice(s.symbol);
            } catch (Exception ex) {
                log.warn("Seed price refresh failed for {}: {}", s.symbol, ex.getMessage());
            }
        }
    }

    /**
     * Tiny internal record to keep seed data readable.
     */
   /* */ //private record SeedStock(String symbol, String companyName, String currentPrice) {}
//}

