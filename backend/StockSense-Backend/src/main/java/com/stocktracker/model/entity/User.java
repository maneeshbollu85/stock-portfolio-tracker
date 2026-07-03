package com.stocktracker.model.entity;

import com.stocktracker.model.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * A person who can log in, receive a virtual cash balance, and own portfolio positions.
 * <p>
 * Why separate {@code User} from {@code Portfolio}?
 * - {@code User} = account + auth + cash balance.
 * - {@code Portfolio} = “what stocks does this user currently hold?” (one row per user+symbol).
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Unique login name (what the user types on registration).
     */
    @Column(nullable = false, unique = true, length = 50)
    private String username;

    /**
     * Used for login recovery, alerts, and “welcome” emails.
     * Must be unique so one email maps to one account.
     */
    @Column(nullable = false, unique = true, length = 120)
    private String email;

    /**
     * BCrypt-hashed password (never store plain text).
     * Length255 is plenty for BCrypt strings.
     */
    @Column(nullable = false, length = 255)
    private String password;

    /**
     * Authorization role (normal user vs admin).
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Role role = Role.USER;

    /**
     * Virtual “cash” for simulated trading. New users start with $10,000.
     * <p>
     * {@code precision} / {@code scale} tell JPA/Hibernate to map this to a DECIMAL in Postgres
     * with enough digits for dollars/cents (and a bit of headroom).
     */
    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal virtualBalance = new BigDecimal("10000.00");

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    /**
     * One user has many portfolio rows (AAPL row, MSFT row, …).
     * <p>
     * {@code mappedBy} means {@link Portfolio#getUser()} owns the foreign key column.
     * We use {@code Builder.Default} so Lombok’s builder initializes empty lists.
     */
    @Builder.Default
    @OneToMany(mappedBy = "user")
    private List<Portfolio> portfolios = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "user")
    private List<StockTransaction> transactions = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "user")
    private List<WatchList> watchLists = new ArrayList<>();

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
