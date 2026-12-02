package com.yujeong.tusori.stock;

import java.math.BigDecimal;
import java.time.Instant;

public record StockQuote(
        String code, long price, long change, BigDecimal changeRate,
        long open, long high, long low, long volume,
        Instant receivedAt, String source
) {
}
