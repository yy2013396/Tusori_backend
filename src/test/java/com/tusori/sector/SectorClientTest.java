package com.tusori.sector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tusori.stock.KisClient;
import com.tusori.stock.Stock;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

class SectorClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final DailyPriceClient daily = new DailyPriceClient(RestClient.builder(), "test");
    private final CompanyQuoteClient quote = new CompanyQuoteClient(mock(KisClient.class));
    private static final LocalDate DATE = LocalDate.of(2026, 12, 1);

    @Test
    void 공공데이터종목코드와일별시세를변환한다() throws Exception {
        var result = mapper.readTree("""
                {"response":{"header":{"resultCode":"00"},"body":{"totalCount":1,"items":{"item":
                {"srtnCd":"A005930","mrktCls":"KOSPI","basDt":"20261201","clpr":"70000",
                "vs":"-100","fltRt":"-0.14","mkp":"70100","hipr":"71000","lopr":"69000",
                "trqu":"500","lstgStCnt":"1000000","mrktTotAmt":"70000000000"}}}}}
                """);
        var page = daily.parse(result, DATE, "KOSPI");
        assertThat(page.prices()).singleElement().satisfies(price -> {
            assertThat(price.getCode()).isEqualTo("005930");
            assertThat(price.getMarketCap()).isEqualTo(70000000000L);
            assertThat(price.getPriceChange()).isEqualTo(-100);
        });
        assertThatThrownBy(() -> daily.parse(result, DATE, "KONEX"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void 현재가와상장주식수로시가총액을계산하고없는지표는미제공으로반환한다() throws Exception {
        var row = mapper.readTree("""
                {"stck_prpr":"70000","prdy_vrss":"100","prdy_vrss_sign":"5","prdy_ctrt":"0.14",
                "stck_oprc":"70100","stck_hgpr":"71000","stck_lwpr":"69000","acml_vol":"500",
                "lstn_stcn":"1000000","per":"10.5","pbr":"1.2","eps":"6666"}
                """);
        var company = quote.parse(new Stock("005930", "삼성전자", "KOSPI", null, DATE), row);
        assertThat(company.Changes()).isEqualTo(-100);
        assertThat(company.Marcap()).isEqualTo(new BigDecimal("70000000000"));
        assertThat(company.PER()).isEqualTo(new BigDecimal("10.5"));
        assertThat(company.DIV()).isEqualTo("미제공");
    }

    @Test
    void 기업개요TSV종목코드와업종을검증한다() {
        String header = "code\tindustry\tlistingDate\tsettleMonth\trepresentative\thomePage\tregion";
        var result = SectorImportRunner.parseProfiles(List.of(header,
                "005930\t전자\t1975-06-11\t12\t대표\thttps://example.com\t경기"));
        assertThat(result).singleElement().satisfies(profile -> {
            assertThat(profile.getCode()).isEqualTo("005930");
            assertThat(profile.getIndustry()).isEqualTo("전자");
        });
        assertThatThrownBy(() -> SectorImportRunner.parseProfiles(List.of(header, "5930\t전자")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
