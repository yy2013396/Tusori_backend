package com.yujeong.tusori.trade;

import com.yujeong.tusori.stock.StockQuote;
import com.yujeong.tusori.stock.StockQuoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class TradeService {

    private final StockQuoteService quoteService;
    private final TradeTransaction transaction;

    public TradeResult order(Long userId, String code, long amount, Trade.Side side) {
        if (code == null || !code.matches("[0-9A-Z]{6}") || amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종목코드와 주문 수량을 확인해주세요.");
        }

        // 외부 API 조회가 끝난 뒤 DB 트랜잭션을 시작한다.
        StockQuote quote = quoteService.getQuote(code);
        if (!code.equals(quote.code()) || quote.price() <= 0
                || quote.receivedAt().isBefore(Instant.now().minusSeconds(15))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "체결 가능한 시세를 확인할 수 없습니다.");
        }

        try {
            return transaction.execute(userId, code, amount, quote.price(), side);
        } catch (ArithmeticException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "주문 금액 또는 수량이 너무 큽니다.");
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    public record TradeResult(long available_assets, long average_purchase, long reserves,
                              long executed_price) {}
}
