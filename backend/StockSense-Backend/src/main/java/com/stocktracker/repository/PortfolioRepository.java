package com.stocktracker.repository;

import com.stocktracker.model.entity.Portfolio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PortfolioRepository extends JpaRepository<Portfolio, Long> {

    List<Portfolio> findByUserId(Long userId);

    Optional<Portfolio> findByUserIdAndStock_Symbol(Long userId, String symbol);

    @Query("""
            select p
            from Portfolio p
            join fetch p.stock s
            where p.user.id = :userId
            order by s.symbol asc
            """)
    List<Portfolio> findByUserIdWithStock(@Param("userId") Long userId);

    @Query("select distinct p.stock.symbol from Portfolio p where p.quantity > 0")
    List<String> findDistinctOwnedStockSymbols();
}

