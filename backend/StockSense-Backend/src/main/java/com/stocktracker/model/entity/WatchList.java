package com.stocktracker.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A user’s alert target for a symbol (price notification once {@link #targetPrice} is reached).
 * <p>
 * {@link #alertSent} prevents emailing the user repeatedly on every scheduler tick.
 */
@Entity
@Table(
        name = "watch_lists",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_watchlist_user_stock",
                columnNames = {"user_id", "stock_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WatchList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal targetPrice;

    /**
     * {@code true} once an alert email was successfully triggered/sent for this watch row.
     */
    @Column(nullable = false)
    @Builder.Default
    private Boolean alertSent = false;
}
