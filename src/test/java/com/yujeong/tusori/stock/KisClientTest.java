package com.yujeong.tusori.stock;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KisClientTest {

    private final KisClient client = new KisClient(RestClient.builder(), "https://example.com", "key", "secret");
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void 현재가와하락폭을변환한다() throws Exception {
        var response = mapper.readTree("""
                {"rt_cd":"0","output":{"stck_prpr":"70000","prdy_vrss":"500",
                "prdy_vrss_sign":"5","prdy_ctrt":"0.71","stck_oprc":"71000",
                "stck_hgpr":"71500","stck_lwpr":"69500","acml_vol":"1000000"}}
                """);

        StockQuote quote = client.parseQuote("005930", response);

        assertThat(quote.price()).isEqualTo(70000L);
        assertThat(quote.change()).isEqualTo(-500L);
        assertThat(quote.changeRate()).isEqualByComparingTo("-0.71");
        assertThat(quote.source()).isEqualTo("KIS_REST");
    }

    @Test
    void 실패한응답을가격으로사용하지않는다() throws Exception {
        var response = mapper.readTree("{\"rt_cd\":\"1\"}");
        assertThatThrownBy(() -> client.parseQuote("005930", response))
                .isInstanceOf(ResponseStatusException.class);
    }
}
