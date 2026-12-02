package com.yujeong.tusori.trade;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "trades", indexes = {
        @Index(name = "idx_trade_user_time", columnList = "user_id,traded_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trade {

    public enum Side { BUY, SELL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 6)
    private String stockCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Side side;

    @Column(nullable = false)
    private long quantity;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false)
    private long totalAmount;

    @Column(name = "traded_at", nullable = false)
    private Instant tradedAt;

    public Trade(Long userId, String stockCode, Side side, long quantity, long price, long totalAmount) {
        this.userId = userId;
        this.stockCode = stockCode;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.totalAmount = totalAmount;
        this.tradedAt = Instant.now();
    }
}
