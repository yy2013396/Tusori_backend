package com.yujeong.tusori.stock;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListedStockClientTest {

    private final ListedStockClient client = new ListedStockClient(RestClient.builder(), "test-key");
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void 단일종목응답에서단축코드와기준일을읽는다() throws Exception {
        String response = """
                {"response":{"header":{"resultCode":"00"},"body":{"items":{"item":{
                "srtnCd":"A005930","itmsNm":"삼성전자","mrktCtg":"KOSPI",
                "crno":"1301110006246","basDt":"20261201"
                }}}}}
                """;

        assertThat(client.parse(mapper.readTree(response), LocalDate.of(2026, 12, 1)))
                .singleElement().satisfies(stock -> {
                    assertThat(stock.getCode()).isEqualTo("005930");
                    assertThat(stock.getName()).isEqualTo("삼성전자");
                    assertThat(stock.getMarket()).isEqualTo("KOSPI");
                });
    }

    @Test
    void 제공기관오류를빈종목목록으로처리하지않는다() throws Exception {
        var response = mapper.readTree("{\"response\":{\"header\":{\"resultCode\":\"30\"}}}");
        assertThatThrownBy(() -> client.parse(response, LocalDate.of(2026, 12, 1)))
                .isInstanceOf(ResponseStatusException.class);
    }
}
