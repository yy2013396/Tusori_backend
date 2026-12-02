package com.tusori.trade;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TradeRepository extends JpaRepository<Trade, Long> {

    Optional<Trade> findByUserIdAndRequestKey(Long userId, String requestKey);

    List<Trade> findByUserIdOrderByTradedAtDesc(Long userId);

    List<Trade> findByUserIdOrderByIdAsc(Long userId);
}
