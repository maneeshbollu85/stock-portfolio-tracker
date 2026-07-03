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
 * One row = “how many shares of this {@link Stock} does this {@link User} own right now?”.
 * <p>
 * Why not store only transactions and compute holdings each time?
 * - You can, but for a responsive dashboard it’s common to keep a “current position” table
 *   updated whenever a trade happens (faster reads; simpler queries).
 * <p>
 * The unique constraint guarantees at most one portfolio row per (user, stock) pair.
 */
@Entity
@Table(
        name = "portfolios",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_portfolio_user_stock",
                columnNames = {"user_id", "stock_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Portfolio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * LAZY: don’t load the full user graph unless we actually access {@code user.getEmail()}, etc.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    /**
     * Whole shares for simplicity (Phase 5 can switch to fractional later if you want).
     */
    @Column(nullable = false)
    @Builder.Default
    private Integer quantity = 0;

    /**
     * Average cost basis per share for the remaining position (used for unrealized P&amp;L).
     */
    @Column(nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal averageBuyPrice = BigDecimal.ZERO;

    /**
     * Total dollars spent to acquire the <em>current</em> open position
     * (typically {@code quantity × averageBuyPrice}, maintained by the trade service).
     */
    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal totalInvested = BigDecimal.ZERO;

    /**
     * Latest market value of this line item ({@code quantity × stock.currentPrice}).
     */
    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal currentValue = BigDecimal.ZERO;

    /**
     * Unrealized gain/loss for this line item ({@code currentValue − totalInvested}).
     */
    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal profitLoss = BigDecimal.ZERO;
}
