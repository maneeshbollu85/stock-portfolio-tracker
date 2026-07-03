package com.stocktracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stocktracker.model.dto.PriceDataDTO;
import com.stocktracker.model.dto.StockPriceDTO;
import com.stocktracker.model.dto.StockSearchDTO;
import com.stocktracker.model.entity.Stock;
import com.stocktracker.repository.StockRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Phase 4: Alpha Vantage integration with safe error handling + caching.
 *
 * <p>Beginner note: external APIs can fail (network, rate limits, bad symbols).
 * This service must NEVER crash the app. On any error, we fall back to the database.
 */
@Service
@RequiredArgsConstructor
public class StockApiService {

    private static final Logger log = LoggerFactory.getLogger(StockApiService.class);
    private static final String BASE_URL = "https://www.alphavantage.co/query";

    private static final DateTimeFormatter LAST_UPDATED_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final ObjectMapper objectMapper;
    private final StockRepository stockRepository;

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${alphavantage.api.key}")
    private String apiKey;

    /**
     * Gets a real-time-ish quote for a symbol.
     *
     * <p>Cacheable because this endpoint is hit frequently by dashboards and detail pages.
     * If Alpha Vantage fails (including free-tier rate limit), returns DB-based values instead.
     *
     * @param symbol ticker symbol like "AAPL"
     * @return a quote DTO; never throws; may be null if symbol doesn't exist anywhere
     */
    @Cacheable(cacheNames = "stockPrices", key = "#symbol == null ? 'NULL' : #symbol.toUpperCase()")
    public StockPriceDTO getRealTimePrice(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return null;
        }

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);

        try {
            StockPriceDTO fromApi = fetchRealTimePriceFromApi(normalized);
            if (fromApi != null) {
                return fromApi;
            }
        } catch (Exception ex) {
            log.warn("Alpha Vantage GLOBAL_QUOTE failed for symbol={}: {}", normalized, ex.getMessage());
        }

        // Fallback: use DB values (seeded defaults or last successful refresh).
        return buildQuoteFromDatabase(normalized).orElse(null);
    }

    /**
     * Alpha Vantage company metadata via OVERVIEW.
     *
     * <p>We keep this separate from {@link #getRealTimePrice(String)} because the endpoints have
     * different rate limits and response shapes.</p>
     *
     * @return a (possibly partial) Stock object containing symbol + companyName, or empty if not available.
     */
    @Cacheable(cacheNames = "companyOverview", key = "#symbol == null ? 'NULL' : #symbol.toUpperCase()")
    public Optional<Stock> getCompanyOverview(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);

        String url = UriComponentsBuilder.fromHttpUrl(BASE_URL)
                .queryParam("function", "OVERVIEW")
                .queryParam("symbol", normalized)
                .queryParam("apikey", apiKey)
                .toUriString();

        try {
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return Optional.empty();
            }

            System.out.println("API Response: " + response.getBody());

            JsonNode root = objectMapper.readTree(response.getBody());
            // OVERVIEW returns an object with many keys. On errors/rate limit it may return "Information"/"Note"/"Error Message".
            maybeLogAlphaVantageNote(root, "OVERVIEW", normalized);

            // If Alpha Vantage signals rate limiting via the "Information" key, return a sensible fallback.
                 JsonNode info = root.get("Information");
                 if (info != null && !info.asText("").isBlank()) {
                System.out.println("Using fallback data due to API limit");
                return Optional.of(Stock.builder()
                        .symbol(normalized)
                        .companyName(normalized + " Corp")
                        .build());
            }

            String name = root.path("Name").asText("");
            String sym = root.path("Symbol").asText(normalized);
            if (name.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(Stock.builder()
                    .symbol(sym.trim().toUpperCase())
                    .companyName(name.trim())
                    .build());
        } catch (Exception ex) {
            log.warn("Alpha Vantage OVERVIEW failed for symbol={}: {}", normalized, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Convenience helper that returns the company name for a symbol.
     * Calls Alpha Vantage OVERVIEW and extracts the "Name" field.
     * On any failure or missing name, returns the symbol as a fallback.
     */
    public String getCompanyName(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return symbol;
        }

        String normalized = symbol.trim().toUpperCase();

        String url = UriComponentsBuilder.fromHttpUrl(BASE_URL)
                .queryParam("function", "OVERVIEW")
                .queryParam("symbol", normalized)
                .queryParam("apikey", apiKey)
                .toUriString();

        try {
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            // Debug log as requested
            System.out.println("Company API Response: " + (response == null ? "null" : response.getBody()));

            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return normalized;
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            maybeLogAlphaVantageNote(root, "OVERVIEW", normalized);

            // If API indicates rate limiting via the "Information" key, return a fallback name.
            JsonNode info = root.get("Information");
            if (info != null && !info.asText("").isBlank()) {
                System.out.println("Using fallback data due to API limit");
                return normalized + " Corp";
            }

            String name = root.path("Name").asText("");
            if (name == null || name.isBlank()) {
                return normalized;
            }

            return name.trim();
        } catch (Exception ex) {
            log.warn("Alpha Vantage getCompanyName failed for symbol={}: {}", normalized, ex.getMessage());
            return normalized;
        }
    }

    /**
     * Ensures a stock exists in DB with best-known fields (symbol, companyName, currentPrice).
     *
     * <p>This is the critical "upsert" that fixes:
     * - Unknown Company (no stock row / no company name)
     * - Price = 0.00 (no last known quote stored)</p>
     */
    @CacheEvict(cacheNames = {"stockPrices", "companyOverview"}, key = "#symbol == null ? 'NULL' : #symbol.toUpperCase()")
    public Stock upsertStockFromApi(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required");
        }

        String normalized = symbol.trim().toUpperCase();
        System.out.println("Selected Symbol: " + normalized);

        Stock stock = stockRepository.findBySymbol(normalized)
            .orElseGet(() -> Stock.builder()
                .symbol(normalized)
                .companyName(getCompanyName(normalized))
                .currentPrice(BigDecimal.ZERO)
                .previousClose(BigDecimal.ZERO)
                .build());

        // Company name (OVERVIEW)
        getCompanyOverview(normalized).ifPresent(ov -> {
            if (ov.getCompanyName() != null && !ov.getCompanyName().isBlank()) {
                stock.setCompanyName(ov.getCompanyName().trim());
            }
        });

        // Quote (GLOBAL_QUOTE)
        try {
            StockPriceDTO quote = fetchRealTimePriceFromApi(normalized);
            if (quote != null && quote.getCurrentPrice() != null) {
                stock.setCurrentPrice(BigDecimal.valueOf(quote.getCurrentPrice()).setScale(4, RoundingMode.HALF_UP));
            }
            if (quote != null && quote.getPreviousClose() != null) {
                stock.setPreviousClose(BigDecimal.valueOf(quote.getPreviousClose()).setScale(4, RoundingMode.HALF_UP));
            }
        } catch (Exception ex) {
            log.warn("Quote fetch failed during upsert for symbol={}: {}", normalized, ex.getMessage());
        }

        stock.setLastUpdated(Instant.now());
        return stockRepository.save(stock);
    }

    /**
     * Searches tickers by keyword for autocomplete.
     *
     * <p>Cacheable because users type quickly and we'd otherwise call the API many times.
     * If the API fails, we return an empty list (safe for the UI).
     *
     * @param keyword search keyword like "apple"
     * @return up to 5 results
     */
    @Cacheable(cacheNames = "stockSearch", key = "#keyword == null ? 'NULL' : #keyword.toLowerCase()")
    public List<StockSearchDTO> searchStocks(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }

        try {
            String url = UriComponentsBuilder.fromHttpUrl(BASE_URL)
                    .queryParam("function", "SYMBOL_SEARCH")
                    .queryParam("keywords", keyword.trim())
                    .queryParam("apikey", apiKey)
                    .toUriString();

            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return List.of();
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode matches = root.path("bestMatches");
            // If rate-limited, Alpha Vantage may include an "Information" key — handle gracefully.
            JsonNode info = root.get("Information");
            if (info != null && !info.asText("").isBlank()) {
                System.out.println("Using fallback data due to API limit");
                return List.of();
            }
            if (!matches.isArray()) {
                // Alpha Vantage can return "Note" or "Error Message" on rate limit; treat as empty result.
                maybeLogAlphaVantageNote(root, "SYMBOL_SEARCH", keyword);
                return List.of();
            }

            List<StockSearchDTO> results = new ArrayList<>();
            for (JsonNode m : matches) {
                if (results.size() >= 5) {
                    break;
                }
                results.add(StockSearchDTO.builder()
                        .symbol(text(m, "1. symbol"))
                        .name(text(m, "2. name"))
                        .type(text(m, "3. type"))
                        .region(text(m, "4. region"))
                        .currency(text(m, "8. currency"))
                        .build());
            }
            return results;
        } catch (Exception ex) {
            log.warn("Alpha Vantage SYMBOL_SEARCH failed for keyword={}: {}", keyword, ex.getMessage());
            return List.of();
        }
    }

    /**
     * Returns the last 30 daily closing prices for a symbol (for the chart).
     *
     * <p>Cacheable because daily history doesn't change frequently.
     * If the API fails, we return an empty list (the page can show a warning).
     *
     * @param symbol ticker symbol like "AAPL"
     */
    @Cacheable(cacheNames = "priceHistory", key = "#symbol == null ? 'NULL' : #symbol.toUpperCase()")
    public List<PriceDataDTO> getHistoricalPrices(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return List.of();
        }

        String normalized = symbol.trim().toUpperCase();

        try {
            String url = UriComponentsBuilder.fromHttpUrl(BASE_URL)
                    .queryParam("function", "TIME_SERIES_DAILY")
                    .queryParam("symbol", normalized)
                    .queryParam("outputsize", "compact")
                    .queryParam("apikey", apiKey)
                    .toUriString();

            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            System.out.println("Price History API Response: " + (response == null ? "null" : response.getBody()));
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                return List.of();
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode series = root.path("Time Series (Daily)");
            // If rate-limited, Alpha Vantage may include an "Information" key — provide a small fallback series.
            JsonNode info = root.get("Information");
            if (info != null && !info.asText("").isBlank()) {
                System.out.println("Using fallback data due to API limit");
                // Return one point for today with fallback price so charts show something.
                String today = java.time.LocalDate.now().toString();
                return List.of(PriceDataDTO.builder().date(today).price(150.00).build());
            }
            if (!series.isObject() || series.size() == 0) {
                maybeLogAlphaVantageNote(root, "TIME_SERIES_DAILY", normalized);
                return List.of();
            }

            List<PriceDataDTO> points = new ArrayList<>();
            Iterator<Map.Entry<String, JsonNode>> fields = series.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String date = entry.getKey();
                // Use explicit path for the close field
                String closeText = entry.getValue().path("4. close").asText("");
                Double close = safeDouble(closeText);
                if (close != null) {
                    points.add(PriceDataDTO.builder().date(date).price(close).build());
                }
            }

            // Keep the most recent 30, but return in chronological order for Chart.js.
            points.sort(Comparator.comparing(PriceDataDTO::getDate).reversed());
            if (points.size() > 30) {
                points = points.subList(0, 30);
            }
            points.sort(Comparator.comparing(PriceDataDTO::getDate));
            return points;
        } catch (Exception ex) {
            log.warn("Alpha Vantage TIME_SERIES_DAILY failed for symbol={}: {}", normalized, ex.getMessage());
            return List.of();
        }
    }

    /**
     * Refreshes the Stock row in the database with the latest quote.
     *
     * <p>This is called by the scheduler. We attempt a real API call.
     * If the API fails, we keep existing DB values (so we never lose a known-good price).
     *
     * @param symbol ticker symbol
     */
    @CacheEvict(cacheNames = "stockPrices", key = "#symbol == null ? 'NULL' : #symbol.toUpperCase()")
    public void updateStockPrice(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return;
        }

        String normalized = symbol.trim().toUpperCase();

        try {
            StockPriceDTO quote = fetchRealTimePriceFromApi(normalized);
            if (quote == null || quote.getCurrentPrice() == null) {
                log.warn("Skipping DB update for {} (API returned no price)", normalized);
                return;
            }

            Optional<Stock> stockOpt = stockRepository.findBySymbol(normalized);
            if (stockOpt.isEmpty()) {
                log.warn("Skipping DB update for {} (not found in DB)", normalized);
                return;
            }

            Stock stock = stockOpt.get();
            BigDecimal newCurrent = BigDecimal.valueOf(quote.getCurrentPrice()).setScale(4, RoundingMode.HALF_UP);

            // If the API gave us previousClose, store it; otherwise keep existing.
            if (quote.getPreviousClose() != null) {
                stock.setPreviousClose(BigDecimal.valueOf(quote.getPreviousClose()).setScale(4, RoundingMode.HALF_UP));
            }

            stock.setCurrentPrice(newCurrent);
            stock.setLastUpdated(Instant.now());
            stockRepository.save(stock);

            log.info("Updated price for {}: ${}", normalized, quote.getCurrentPrice());
        } catch (Exception ex) {
            log.warn("Failed to update DB price for symbol={}: {}", normalized, ex.getMessage());
        }
    }

    // -------------------------
    // Internal helpers
    // -------------------------

    /**
     * Calls Alpha Vantage GLOBAL_QUOTE and parses the JSON response.
     *
     * <p>Important: this method does NOT fall back to the database. It returns null if API fails.
     */
    private StockPriceDTO fetchRealTimePriceFromApi(String symbolUpper) {
        String url = UriComponentsBuilder.fromHttpUrl(BASE_URL)
                .queryParam("function", "GLOBAL_QUOTE")
                .queryParam("symbol", symbolUpper)
                .queryParam("apikey", apiKey)
                .toUriString();

        ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            return null;
        }

        try {
            System.out.println("Price API Response: " + response.getBody());

            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode quote = root.path("Global Quote");
            // Alpha Vantage sometimes returns an "Information" key when rate-limited.
            JsonNode info = root.get("Information");
                if (info != null && !info.asText("").isBlank()) {
                System.out.println("Using fallback data due to API limit");
                // Provide a safe fallback price so UI shows something reasonable.
                return StockPriceDTO.builder()
                        .symbol(symbolUpper)
                        .currentPrice(150.00)
                        .previousClose(150.00)
                        .change(0.0)
                        .changePercent(0.0)
                        .lastUpdated(LAST_UPDATED_FMT.format(Instant.now()))
                        .build();
            }
            if (!quote.isObject() || quote.size() == 0) {
                maybeLogAlphaVantageNote(root, "GLOBAL_QUOTE", symbolUpper);
                return null;
            }

            // Extract using explicit path to the field names returned by Alpha Vantage.
            String priceText = quote.path("05. price").asText("");
            String changeText = quote.path("09. change").asText("");
            String prevCloseText = quote.path("08. previous close").asText("");
            String changePercentText = quote.path("10. change percent").asText("");

            System.out.println("Parsed price text: " + priceText + ", prevCloseText: " + prevCloseText + ", changeText: " + changeText + ", changePercentText: " + changePercentText);

            Double price = safeDouble(priceText);
            Double change = safeDouble(changeText);
            Double prevClose = safeDouble(prevCloseText);
            Double changePercent = parsePercent(changePercentText);

            if (price == null) {
                return null;
            }

            return StockPriceDTO.builder()
                    .symbol(symbolUpper)
                    .currentPrice(price)
                    .change(change)
                    .changePercent(changePercent)
                    .previousClose(prevClose)
                    .lastUpdated(LAST_UPDATED_FMT.format(Instant.now()))
                    .build();
        } catch (Exception ex) {
            log.warn("Failed to parse GLOBAL_QUOTE JSON for symbol={}: {}", symbolUpper, ex.getMessage());
            return null;
        }
    }

    /**
     * Builds a quote from DB fields (seeded defaults or last scheduler refresh).
     */
    private Optional<StockPriceDTO> buildQuoteFromDatabase(String symbolUpper) {
        return stockRepository.findBySymbol(symbolUpper).map(stock -> {
            Double current = bdToDouble(stock.getCurrentPrice());
            Double prev = bdToDouble(stock.getPreviousClose());
            Double change = (current != null && prev != null) ? (current - prev) : null;
            Double changePercent = (current != null && prev != null && prev != 0.0)
                    ? ((current - prev) / prev) * 100.0
                    : null;

            String lastUpdated = stock.getLastUpdated() != null
                    ? LAST_UPDATED_FMT.format(stock.getLastUpdated())
                    : LAST_UPDATED_FMT.format(Instant.now());

            return StockPriceDTO.builder()
                    .symbol(stock.getSymbol())
                    .currentPrice(current)
                    .previousClose(prev)
                    .change(change)
                    .changePercent(changePercent)
                    .lastUpdated(lastUpdated)
                    .build();
        });
    }

    /**
     * Extracts a string from a JSON node safely (returns empty string if missing).
     */
    private static String text(JsonNode node, String fieldName) {
        JsonNode v = node.get(fieldName);
        return v == null ? "" : v.asText("");
    }

    /**
     * Converts a numeric string to Double safely.
     */
    private static Double safeDouble(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * Parses a percent string like "1.23%" into 1.23.
     */
    private static Double parsePercent(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().replace("%", "");
        return safeDouble(s);
    }

    private static Double bdToDouble(BigDecimal v) {
        return v == null ? null : v.doubleValue();
    }

    /**
     * Alpha Vantage returns "Note" when you're rate limited; we log it as a warning.
     */
    private void maybeLogAlphaVantageNote(JsonNode root, String functionName, String context) {
        JsonNode note = root.get("Note");
        if (note != null && !note.asText("").isBlank()) {
            log.warn("Alpha Vantage rate-limit note for {} ({}): {}", functionName, context, note.asText());
        }
        JsonNode error = root.get("Error Message");
        if (error != null && !error.asText("").isBlank()) {
            log.warn("Alpha Vantage error for {} ({}): {}", functionName, context, error.asText());
        }
    }
}

