package com.yujeong.tusori.stock;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class KisTradeMessage {

    private static final int FIELD_COUNT = 46;

    private KisTradeMessage() {
    }

    static List<StockQuote> parse(String message, Instant receivedAt) {
        String[] parts = message.split("\\|", 4);
        if (parts.length != 4 || !"0".equals(parts[0]) || !"H0STCNT0".equals(parts[1])) {
            return List.of();
        }
        try {
            int count = Integer.parseInt(parts[2]);
            String[] fields = parts[3].split("\\^", -1);
            if (count < 1 || count > 1000 || fields.length != count * FIELD_COUNT) {
                return List.of();
            }
            List<StockQuote> quotes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int offset = i * FIELD_COUNT;
                String code = fields[offset];
                long price = Long.parseLong(fields[offset + 2]);
                if (!code.matches("[0-9A-Z]{6}") || price <= 0) {
                    return List.of();
                }
                long change = Long.parseLong(fields[offset + 4]);
                BigDecimal rate = new BigDecimal(fields[offset + 5]);
                String sign = fields[offset + 3];
                if ("4".equals(sign) || "5".equals(sign)) {
                    change = -Math.abs(change);
                    rate = rate.abs().negate();
                }
                quotes.add(new StockQuote(code, price, change, rate,
                        Long.parseLong(fields[offset + 7]), Long.parseLong(fields[offset + 8]),
                        Long.parseLong(fields[offset + 9]), Long.parseLong(fields[offset + 13]),
                        receivedAt, "KIS_WEBSOCKET"));
            }
            return quotes;
        } catch (NumberFormatException e) {
            return List.of();
        }
    }
}
