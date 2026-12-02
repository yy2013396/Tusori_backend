package com.yujeong.tusori.trade;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigInteger;
import java.time.Instant;

@Entity
@Table(name = "holdings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_holding_user_stock", columnNames = {"user_id", "stock_code"})
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stock_code", nullable = false, length = 6)
    private String stockCode;

    @Column(nullable = false)
    private long quantity;

    @Column(nullable = false)
    private long totalCost;

    @Column(nullable = false)
    private Instant purchasedAt;

    public Holding(Long userId, String stockCode) {
        this.userId = userId;
        this.stockCode = stockCode;
        this.purchasedAt = Instant.now();
    }

    public void buy(long amount, long cost) {
        if (amount <= 0 || cost <= 0) {
            throw new IllegalArgumentException("거래 수량과 금액을 확인해주세요.");
        }
        quantity = Math.addExact(quantity, amount);
        totalCost = Math.addExact(totalCost, cost);
    }

    public void sell(long amount) {
        if (amount <= 0 || amount > quantity) {
            throw new IllegalArgumentException("보유 수량이 부족합니다.");
        }
        long soldCost = BigInteger.valueOf(totalCost)
                .multiply(BigInteger.valueOf(amount))
                .divide(BigInteger.valueOf(quantity)).longValueExact();
        totalCost -= soldCost;
        quantity -= amount;
    }

    public long averagePurchase() {
        return quantity == 0 ? 0 : totalCost / quantity;
    }
}
