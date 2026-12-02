package com.tusori.market;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MarketData(Index kospi, Index kosdaq, ExchangeRate usdkrw_data,
                         List<RankedStock> top_5_kospi, List<RankedStock> top_5_kosdaq,
                         List<RankedStock> top_5_konex, LocalDate konex_date, Instant fetched_at) {

    public record Index(BigDecimal Close, BigDecimal Comp, BigDecimal Change) {}

    public record RankedStock(String Name, String Close, long Changes, BigDecimal ChagesRatio, long Volume) {}

    public record ExchangeRate(BigDecimal close_price, BigDecimal price_change,
                               BigDecimal percentage_change, LocalDate date) {}

    public record DailyRank(LocalDate date, List<RankedStock> stocks) {}
}
