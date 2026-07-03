package com.stocktracker.model.entity;

import com.stocktracker.model.enums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Immutable-style record of a single BUY or SELL.
 * <p>
 * We name the class {@code StockTransaction} (instead of {@code Transaction}) because:
 * - “Transaction” is overloaded in Java/Spring (database transactions, {@code @Transactional}, …).
 * - The SQL table name {@code stock_transactions} avoids any dialect quirks around the word “transaction”.
 * <p>
 * This is the entity described in your spec as “Transaction Entity”.
 */
@Entity
@Table(name = "stock_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    private Stock stock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionType type;

    @Column(nullable = false)
    private Integer quantity;

    /**
     * Market price at execution time (per share).
     */
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal priceAtTransaction;

    /**
     * Total dollars moved by the trade ({@code quantity × priceAtTransaction}).
     */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    /**
     * When the trade happened (server time). Defaults to “now” on insert.
     */
    @Column(nullable = false)
    private Instant transactionDate;

    @PrePersist
    void onCreate() {
        if (transactionDate == null) {
            transactionDate = Instant.now();
        }
    }
}
