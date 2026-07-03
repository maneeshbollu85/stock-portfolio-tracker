package com.stocktracker.repository;

import com.stocktracker.model.entity.WatchList;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WatchListRepository extends JpaRepository<WatchList, Long> {

    @Query("""
            select wl
            from WatchList wl
            join fetch wl.stock s
            where wl.user.id = :userId
            order by s.symbol asc
            """)
    List<WatchList> findByUserId(@Param("userId") Long userId);

    List<WatchList> findByAlertSentFalse();

    Optional<WatchList> findByUserIdAndStock_Symbol(Long userId, String symbol);
}

