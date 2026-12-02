package com.tusori.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tusori.stock.KisClient;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class MarketClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final KisMarketClient kis = new KisMarketClient(mock(KisClient.class));
    private final KonexMarketClient konex = new KonexMarketClient(RestClient.builder(), "test");
    private final ExchangeRateClient exchange = new ExchangeRateClient(RestClient.builder());

    @Test
    void 지수하락폭과등락률의부호를처리한다() throws Exception {
        var output = mapper.readTree("""
                {"bstp_nmix_prpr":"2500.50","bstp_nmix_prdy_vrss":"10.20",
                "prdy_vrss_sign":"5","bstp_nmix_prdy_ctrt":"0.41"}
                """);

        var index = kis.parseIndex(output);
        assertThat(index.Close()).isEqualByComparingTo("2500.50");
        assertThat(index.Comp()).isEqualByComparingTo("-10.20");
        assertThat(index.Change()).isEqualByComparingTo("-0.41");
    }

    @Test
    void 거래량기준상위다섯종목을반환한다() {
        var rows = mapper.createArrayNode();
        for (int i = 1; i <= 6; i++) {
            rows.addObject().put("hts_kor_isnm", "종목" + i).put("stck_prpr", "10000")
                    .put("prdy_vrss_sign", "2").put("prdy_vrss", "100")
                    .put("prdy_ctrt", "1.01").put("acml_vol", i * 100);
        }
        var rank = kis.parseRank(rows);
        assertThat(rank).extracting(MarketData.RankedStock::Volume)
                .containsExactly(600L, 500L, 400L, 300L, 200L);
    }

    @Test
    void 코넥스종가는기준일과시장구분을검증한다() throws Exception {
        var date = LocalDate.of(2026, 12, 1);
        var response = mapper.readTree("""
                {"response":{"header":{"resultCode":"00"},"body":{"totalCount":1,"items":{"item":[
                {"basDt":"20261201","mrktCls":"KONEX","itmsNm":"테스트종목",
                "clpr":"5000","vs":"-100","fltRt":"-1.96","trqu":"300"}
                ]}}}}
                """);
        var rank = konex.parse(response, date);
        assertThat(rank.date()).isEqualTo(date);
        assertThat(rank.stocks()).singleElement().satisfies(stock -> {
            assertThat(stock.Close()).isEqualTo("5000");
            assertThat(stock.Changes()).isEqualTo(-100);
            assertThat(stock.Volume()).isEqualTo(300);
        });
        assertThatThrownBy(() -> konex.parse(response, date.minusDays(1)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void 일부종목만조회된응답은전체시장순위로사용하지않는다() throws Exception {
        var response = mapper.readTree("""
                {"response":{"header":{"resultCode":"00"},"body":{"totalCount":2,"items":{"item":[]}}}}
                """);
        assertThatThrownBy(() -> konex.parse(response, LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void 환율은직전영업일기준으로변동률을계산한다() throws Exception {
        var response = mapper.readTree("""
                [{"date":"2026-11-30","base":"USD","quote":"KRW","rate":1414},
                 {"date":"2026-11-27","base":"USD","quote":"KRW","rate":1400}]
                """);
        var rate = exchange.parse(response);
        assertThat(rate.date()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(rate.close_price()).isEqualByComparingTo("1414");
        assertThat(rate.price_change()).isEqualByComparingTo("14");
        assertThat(rate.percentage_change()).isEqualByComparingTo("1.00");
    }

    @Test
    void 없는값을임의의시장시세로대체하지않는다() {
        assertThatThrownBy(() -> kis.parseIndex(mapper.createObjectNode()))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> exchange.parse(mapper.createArrayNode()))
                .isInstanceOf(ResponseStatusException.class);
    }
}
