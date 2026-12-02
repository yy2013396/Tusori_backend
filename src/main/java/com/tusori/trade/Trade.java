package com.tusori.trade;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "trades", uniqueConstraints = @UniqueConstraint(name = "uk_trade_request", columnNames = {"user_id", "request_key"}), indexes = {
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

    @Column(name = "request_key", length = 64)
    private String requestKey;

    private Long resultAssets;
    private Long resultAverage;
    private Long resultQuantity;

    public void recordRequest(String key, TradeService.TradeResult result) {
        requestKey = key;
        resultAssets = result.available_assets();
        resultAverage = result.average_purchase();
        resultQuantity = result.reserves();
    }

    public TradeService.TradeResult replay(String code, long amount, Side requestedSide) {
        if (!stockCode.equals(code) || quantity != amount || side != requestedSide) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "이미 다른 주문에 사용된 요청 키입니다.");
        }
        return new TradeService.TradeResult(resultAssets, resultAverage, resultQuantity, price);
    }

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
