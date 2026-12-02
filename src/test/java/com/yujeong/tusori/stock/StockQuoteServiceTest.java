package com.yujeong.tusori.stock;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class StockQuoteServiceTest {

    private final StockRepository repository = mock(StockRepository.class);
    private final KisClient client = mock(KisClient.class);
    private final StockQuoteService service = new StockQuoteService(repository, client);

    @Test
    void 최근체결가가있으면추가API호출없이반환한다() {
        when(repository.existsById("005930")).thenReturn(true);
        StockQuote recent = quote(70000, Instant.now(), "KIS_WEBSOCKET");
        service.update(recent);
        service.update(quote(69000, recent.receivedAt().minusSeconds(1), "KIS_WEBSOCKET"));

        assertThat(service.getQuote("005930")).isEqualTo(recent);
        verifyNoInteractions(client);
    }

    @Test
    void 오래된체결가는REST현재가로대체한다() {
        when(repository.existsById("005930")).thenReturn(true);
        service.update(quote(69000, Instant.now().minusSeconds(20), "KIS_WEBSOCKET"));
        StockQuote current = quote(70000, Instant.now(), "KIS_REST");
        when(client.getQuote("005930")).thenReturn(current);

        assertThat(service.getQuote("005930")).isEqualTo(current);
        verify(client).getQuote("005930");
    }

    @Test
    void 미등록종목은외부API를호출하지않는다() {
        assertThatThrownBy(() -> service.getQuote("005930")).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(client);
    }

    private StockQuote quote(long price, Instant time, String source) {
        return new StockQuote("005930", price, 0, BigDecimal.ZERO, price, price, price, 1, time, source);
    }
}
