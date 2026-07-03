package com.stocktracker.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stocktracker.model.dto.PriceDataDTO;
import com.stocktracker.model.dto.StockPriceDTO;
import com.stocktracker.model.dto.StockSearchDTO;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.repository.StockRepository;
import com.stocktracker.service.StockApiService;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Phase 4: Stock endpoints for search/autocomplete and a stock detail page.
 *
 * <p>Beginner note: These endpoints are protected by Spring Security already
 * (see {@code SecurityConfig}: everything except /login and /register requires auth).
 */
@Controller
@RequestMapping("/stocks")
@RequiredArgsConstructor
public class StockController {

    private static final Logger log = LoggerFactory.getLogger(StockController.class);

    private final StockApiService stockApiService;
    private final StockRepository stockRepository;
    private final ObjectMapper objectMapper;

    /**
     * Autocomplete endpoint used by the navbar search box.
     *
     * @param keyword user input
     * @return up to 5 matches (JSON)
     */
    @GetMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<StockSearchDTO> search(@RequestParam(name = "q", required = false) String keyword) {
        return stockApiService.searchStocks(keyword);
    }

    /**
     * Returns the current quote as JSON (for real-time refresh on the frontend).
     */
    @GetMapping(value = "/{symbol}/price", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public StockPriceDTO getPrice(@PathVariable String symbol) {
        return stockApiService.getRealTimePrice(symbol);
    }

    /**
     * Returns the 10 seeded stocks with their current prices.
     *
     * <p>Beginner note: we avoid returning {@link Stock} entities directly as JSON because
     * JPA relationships can create large payloads and serialization issues.
     */
    @GetMapping(value = "/top-movers", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<Map<String, Object>> topMovers() {
        List<Stock> stocks = stockRepository.findAll();

        return stocks.stream()
                .limit(10)
                .map(s -> {
                    StockPriceDTO quote = stockApiService.getRealTimePrice(s.getSymbol());
                    Map<String, Object> m = new HashMap<>();
                    m.put("symbol", s.getSymbol());
                    m.put("companyName", s.getCompanyName());
                    m.put("price", quote != null ? quote.getCurrentPrice() : null);
                    m.put("change", quote != null ? quote.getChange() : null);
                    m.put("changePercent", quote != null ? quote.getChangePercent() : null);
                    m.put("lastUpdated", quote != null ? quote.getLastUpdated() : null);
                    return m;
                })
                .toList();
    }

    /**
     * Stock detail page (Thymeleaf) with quote + 30-day chart.
     *
     * <p>If Alpha Vantage fails, we still render the page using DB data and show a warning.
     */
    @GetMapping("/{symbol}")
    public String stockDetail(@PathVariable String symbol, Model model) {
        String normalized = symbol == null ? "" : symbol.trim().toUpperCase(Locale.ROOT);
        System.out.println("Selected Symbol: " + normalized);

        // Ensure we have a DB row for any symbol the user visits (search results are not limited to seeded symbols).
        // This fixes "Unknown Company" and "Price 0.00" caused by missing/empty DB fields.
        try {
            stockApiService.upsertStockFromApi(normalized);
        } catch (Exception e) {
            // Never break the page if the external API fails.
            log.warn("Stock upsert failed for {}: {}", normalized, e.getMessage());
        }

        Stock stock = stockRepository.findBySymbol(normalized)
            .orElseGet(() -> Stock.builder()
                .symbol(normalized)
                .companyName(stockApiService.getCompanyName(normalized))
                .build());

        StockPriceDTO quote = stockApiService.getRealTimePrice(normalized);
        List<PriceDataDTO> history = stockApiService.getHistoricalPrices(normalized);

        boolean dataDelayed = (quote == null || quote.getCurrentPrice() == null || history.isEmpty());

        model.addAttribute("stock", stock);
        model.addAttribute("quote", quote);
        // Expose price history as a real JSON array via Thymeleaf JS inlining.
        model.addAttribute("priceHistory", history);
        model.addAttribute("dataDelayed", dataDelayed);
        model.addAttribute("dataDelayedMessage", dataDelayed ? "Price data may be delayed." : "");

        try {
            model.addAttribute("priceHistoryJson", objectMapper.writeValueAsString(history));
            System.out.println("Price history JSON for " + normalized + ": " + objectMapper.writeValueAsString(history));
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize price history JSON for {}: {}", normalized, e.getMessage());
            model.addAttribute("priceHistoryJson", "[]");
        }

        return "stock-detail";
    }

    /**
     * Convenience: quick "does this stock exist in DB" check.
     * Not required by Phase 4, but useful during development.
     */
    @GetMapping(value = "/{symbol}/exists", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> exists(@PathVariable String symbol) {
        String normalized = symbol == null ? "" : symbol.trim().toUpperCase(Locale.ROOT);
        boolean exists = stockRepository.existsBySymbol(normalized);
        return ResponseEntity.ok(Map.of("symbol", normalized, "exists", exists));
    }
}

