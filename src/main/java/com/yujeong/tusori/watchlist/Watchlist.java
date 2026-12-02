package com.yujeong.tusori.watchlist;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "watchlists", uniqueConstraints = {
        @UniqueConstraint(name = "uk_watchlist_user_stock", columnNames = {"user_id", "stock_code"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Watchlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stock_code", nullable = false, length = 6)
    private String stockCode;

    @Column(nullable = false)
    private Instant createdAt;

    public Watchlist(Long userId, String stockCode) {
        this.userId = userId;
        this.stockCode = stockCode;
        this.createdAt = Instant.now();
    }
}
