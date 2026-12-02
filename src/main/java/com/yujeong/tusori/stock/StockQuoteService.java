package com.yujeong.tusori.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class StockQuoteService {

    private final StockRepository repository;
    private final KisClient client;
    private final ConcurrentHashMap<String, StockQuote> realtime = new ConcurrentHashMap<>();

    public void update(StockQuote quote) {
        realtime.compute(quote.code(), (code, previous) ->
                previous == null || !quote.receivedAt().isBefore(previous.receivedAt()) ? quote : previous);
    }

    public StockQuote getQuote(String code) {
        if (!repository.existsById(code)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "등록되지 않은 종목입니다.");
        }
        StockQuote latest = realtime.get(code);
        if (latest != null && latest.receivedAt().isAfter(Instant.now().minusSeconds(10))) {
            return latest;
        }
        return client.getQuote(code);
    }
}
