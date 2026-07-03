package com.stocktracker.repository;

import com.stocktracker.model.entity.StockTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {
    @Query("""
            select st
            from StockTransaction st
            join fetch st.stock s
            where st.user.id = :userId
            order by st.transactionDate desc
            """)
    List<StockTransaction> findHistoryWithStockByUserId(@Param("userId") Long userId);

    @Query("""
            select st
            from StockTransaction st
            join fetch st.stock s
            where st.user.id = :userId
            order by st.transactionDate desc
            """)
    List<StockTransaction> findRecentWithStockByUserId(@Param("userId") Long userId, Pageable pageable);
}

