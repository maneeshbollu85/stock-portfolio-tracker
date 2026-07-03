package com.stocktracker.repository;

import com.stocktracker.model.entity.Stock;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockRepository extends JpaRepository<Stock, Long> {

    boolean existsBySymbol(String symbol);

    Optional<Stock> findBySymbol(String symbol);
}

