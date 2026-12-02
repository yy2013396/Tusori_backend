package com.tusori.market;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MarketServiceTest {

    private final KisMarketClient kis = mock(KisMarketClient.class);
    private final KonexMarketClient konex = mock(KonexMarketClient.class);
    private final ExchangeRateClient exchange = mock(ExchangeRateClient.class);
    private final MarketService service = new MarketService(kis, konex, exchange);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MarketController(service)).build();

    @Test
    void 기존홈화면응답을유지하고반복호출에서시세를재사용한다() throws Exception {
        var index = new MarketData.Index(new BigDecimal("2500.50"), BigDecimal.TEN, BigDecimal.ONE);
        var stocks = List.of(new MarketData.RankedStock("테스트", "5000", 100, BigDecimal.ONE, 300));
        var date = LocalDate.of(2026, 12, 1);
        when(kis.index("0001")).thenReturn(index);
        when(kis.index("1001")).thenReturn(index);
        when(kis.volumeRank("0001")).thenReturn(stocks);
        when(kis.volumeRank("1001")).thenReturn(stocks);
        when(konex.latest()).thenReturn(new MarketData.DailyRank(date, stocks));
        when(exchange.latest()).thenReturn(new MarketData.ExchangeRate(
                new BigDecimal("1400"), BigDecimal.TEN, BigDecimal.ONE, date));

        var first = service.home();
        assertThat(service.home()).isSameAs(first);

        mvc.perform(get("/fastapi/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kospi.Close").value(2500.5))
                .andExpect(jsonPath("$.kospi.Comp").value(10))
                .andExpect(jsonPath("$.kosdaq.Change").value(1))
                .andExpect(jsonPath("$.usdkrw_data.close_price").value(1400))
                .andExpect(jsonPath("$.top_5_kospi[0].Name").value("테스트"))
                .andExpect(jsonPath("$.top_5_kosdaq[0].ChagesRatio").value(1))
                .andExpect(jsonPath("$.top_5_konex[0].Volume").value(300))
                .andExpect(jsonPath("$.konex_date").exists());

        verify(kis, times(1)).index("0001");
        verify(kis, times(1)).index("1001");
        verify(kis, times(1)).volumeRank("0001");
        verify(kis, times(1)).volumeRank("1001");
        verify(konex, times(1)).latest();
        verify(exchange, times(1)).latest();
    }
}
