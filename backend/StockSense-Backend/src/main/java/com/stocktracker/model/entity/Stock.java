package com.stocktracker.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A tradable security identified by a ticker symbol (e.g. {@code AAPL}).
 * <p>
 * We keep “latest quote fields” here ({@link #currentPrice}) for fast reads on dashboards.
 * Historical prices belong in {@link PriceHistory}.
 */
@Entity
@Table(name = "stocks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Ticker symbol. Unique so we never accidentally create two “AAPL” rows.
     */
    @Column(nullable = false, unique = true, length = 16)
    private String symbol;

    @Column(nullable = false, length = 200)
    private String companyName;

    @Column(nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal currentPrice = BigDecimal.ZERO;

    /**
     * Yesterday’s close helps compute “today’s % change” on the UI.
     */
    @Column(nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal previousClose = BigDecimal.ZERO;

    /**
     * When {@link #currentPrice} was last refreshed (API call / scheduler).
     */
    @Column(nullable = false)
    private Instant lastUpdated;

    @Builder.Default
    @OneToMany(mappedBy = "stock")
    private List<Portfolio> portfolios = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "stock")
    private List<StockTransaction> transactions = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "stock")
    private List<WatchList> watchLists = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "stock")
    private List<PriceHistory> priceHistories = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (lastUpdated == null) {
            lastUpdated = Instant.now();
        }
    }

    @PreUpdate
    void onUpdate() {
        lastUpdated = Instant.now();
    }
}
