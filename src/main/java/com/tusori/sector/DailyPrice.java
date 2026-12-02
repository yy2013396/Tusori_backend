package com.tusori.sector;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "daily_prices")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DailyPrice {

    @Id
    @Column(length = 6)
    private String code;

    @Column(nullable = false)
    private LocalDate baseDate;

    private long price;
    private long priceChange;

    @Column(precision = 12, scale = 4, nullable = false)
    private BigDecimal changeRate;

    private long openPrice;
    private long highPrice;
    private long lowPrice;
    private long volume;
    private long listedShares;
    private long marketCap;

    public DailyPrice(String code, LocalDate baseDate, long price, long priceChange, BigDecimal changeRate,
                      long openPrice, long highPrice, long lowPrice, long volume, long listedShares, long marketCap) {
        this.code = code;
        this.baseDate = baseDate;
        this.price = price;
        this.priceChange = priceChange;
        this.changeRate = changeRate;
        this.openPrice = openPrice;
        this.highPrice = highPrice;
        this.lowPrice = lowPrice;
        this.volume = volume;
        this.listedShares = listedShares;
        this.marketCap = marketCap;
    }
}
