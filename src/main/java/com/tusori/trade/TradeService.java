package com.tusori.trade;

import com.tusori.stock.StockQuote;
import com.tusori.stock.StockQuoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class TradeService {

    private final StockQuoteService quoteService;
    private final TradeTransaction transaction;
    private final TradeRepository trades;

    public TradeResult order(Long userId, String code, long amount, Trade.Side side) {
        return order(userId, code, amount, side, null);
    }

    public TradeResult order(Long userId, String code, long amount, Trade.Side side, String idempotencyKey) {
        if (code == null || !code.matches("[0-9A-Z]{6}") || amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종목코드와 주문 수량을 확인해주세요.");
        }

        String requestKey = requestKey(idempotencyKey);
        if (requestKey != null) {
            var previous = trades.findByUserIdAndRequestKey(userId, requestKey);
            if (previous.isPresent()) {
                return previous.get().replay(code, amount, side);
            }
        }

        // 외부 API 조회가 끝난 뒤 DB 트랜잭션을 시작한다.
        StockQuote quote = quoteService.getQuote(code);
        if (!code.equals(quote.code()) || quote.price() <= 0
                || quote.receivedAt().isBefore(Instant.now().minusSeconds(15))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "체결 가능한 시세를 확인할 수 없습니다.");
        }

        try {
            return transaction.execute(userId, code, amount, quote.price(), side, requestKey);
        } catch (ArithmeticException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "주문 금액 또는 수량이 너무 큽니다.");
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private String requestKey(String key) {
        if (key == null) {
            return null;
        }
        if (!key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "요청 키 형식을 확인해주세요.");
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record TradeResult(long available_assets, long average_purchase, long reserves,
                              long executed_price) {}
}
