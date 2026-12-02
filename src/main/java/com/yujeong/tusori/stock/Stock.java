package com.yujeong.tusori.stock;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "stocks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stock {

    @Id
    @Column(length = 6)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String market;

    @Column(length = 13)
    private String corporateNumber;

    @Column(nullable = false)
    private LocalDate baseDate;

    public Stock(String code, String name, String market, String corporateNumber, LocalDate baseDate) {
        this.code = code;
        this.name = name;
        this.market = market;
        this.corporateNumber = corporateNumber;
        this.baseDate = baseDate;
    }

    public void update(Stock stock) {
        if (!stock.baseDate.isBefore(baseDate)) {
            name = stock.name;
            market = stock.market;
            corporateNumber = stock.corporateNumber;
            baseDate = stock.baseDate;
        }
    }
}
