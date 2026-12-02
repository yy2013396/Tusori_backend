package com.tusori.market;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class MarketService {

    private final KisMarketClient kis;
    private final KonexMarketClient konex;
    private final ExchangeRateClient exchangeRates;
    private MarketData cached;
    private MarketData.ExchangeRate cachedRate;
    private Instant rateExpiresAt = Instant.EPOCH;

    public synchronized MarketData home() {
        if (cached != null && cached.fetched_at().isAfter(Instant.now().minusSeconds(30))) {
            return cached;
        }
        var kospi = kis.index("0001");
        var kosdaq = kis.index("1001");
        var topKospi = kis.volumeRank("0001");
        var topKosdaq = kis.volumeRank("1001");
        var dailyRank = konex.latest();

        if (cachedRate == null || !Instant.now().isBefore(rateExpiresAt)) {
            cachedRate = exchangeRates.latest();
            rateExpiresAt = Instant.now().plusSeconds(1800);
        }

        cached = new MarketData(kospi, kosdaq, cachedRate, topKospi, topKosdaq,
                dailyRank.stocks(), dailyRank.date(), Instant.now());
        return cached;
    }
}
