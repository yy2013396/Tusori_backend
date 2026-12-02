package com.yujeong.tusori.watchlist;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {

    Optional<Watchlist> findByUserIdAndStockCode(Long userId, String stockCode);

    List<Watchlist> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
