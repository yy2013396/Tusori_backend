package com.tusori.sector;

import com.tusori.stock.Stock;
import com.tusori.stock.StockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class SectorServiceTest {

    @Autowired
    private SectorService service;
    @Autowired
    private SectorImportService importer;
    @Autowired
    private StockRepository stocks;
    @Autowired
    private DailyPriceRepository prices;
    @MockitoBean
    private CompanyQuoteClient quotes;

    private static final LocalDate DATE = LocalDate.of(2026, 12, 1);
    private static final String INDUSTRY = "테스트업종";

    @Test
    void 업종별종목과기업개요배열및동종시장비교종목을반환한다() throws Exception {
        Stock first = stock("989001", "테스트A", "KOSPI");
        Stock second = stock("989002", "테스트B", "KOSPI");
        stock("989003", "테스트C", "KOSDAQ");
        importer.saveProfiles(List.of(profile("989001"), profile("989002"), profile("989003")));
        importer.savePrices(List.of(price("989001", DATE, 10000), price("989002", DATE, 20000),
                price("989003", DATE, 30000)));

        when(quotes.current(argThat(s -> s != null && s.getCode().equals(first.getCode()))))
                .thenReturn(info(first));
        when(quotes.current(argThat(s -> s != null && s.getCode().equals(second.getCode()))))
                .thenReturn(info(second));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new SectorController(service)).build();
        mvc.perform(get("/fastapi/sic"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.KOSPI").isArray())
                .andExpect(jsonPath("$.KOSDAQ").isArray())
                .andExpect(jsonPath("$.KONEX").isArray());
        assertThat(service.sectors().get("KOSPI")).contains(INDUSTRY);
        assertThat(service.sectors().get("KOSDAQ")).contains(INDUSTRY);

        mvc.perform(get("/fastapi/sic/{sector}", INDUSTRY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].Close").value("10000"));
        mvc.perform(get("/fastapi/sic/{sector}/{name}", INDUSTRY, "테스트A"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company_info.Code").value("989001"))
                .andExpect(jsonPath("$.company_info.DIV").value("미제공"))
                .andExpect(jsonPath("$.company_content[0].Industry").value(INDUSTRY))
                .andExpect(jsonPath("$.top_5_stocks_info.length()").value(2))
                .andExpect(jsonPath("$.top_5_stocks_info[0].Code").value("989002"));
        verify(quotes, times(2)).current(any(Stock.class));
        mvc.perform(get("/fastapi/sic/{sector}/{name}", INDUSTRY, "없는종목"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 오래된시세는최신일별시세를덮어쓰지않는다() {
        stock("989004", "테스트D", "KONEX");
        importer.savePrices(List.of(price("989004", DATE, 10000)));
        importer.savePrices(List.of(price("989004", DATE.minusDays(1), 9000)));
        assertThat(prices.findById("989004").orElseThrow().getPrice()).isEqualTo(10000);
    }

    private Stock stock(String code, String name, String market) {
        return stocks.saveAndFlush(new Stock(code, name, market, null, DATE));
    }

    private CompanyProfile profile(String code) {
        return new CompanyProfile(code, INDUSTRY, "2024-01-01", "12", "대표", "", "서울");
    }

    private DailyPrice price(String code, LocalDate date, long value) {
        return new DailyPrice(code, date, value, 100, BigDecimal.ONE,
                value, value, value, 200, 1000, value * 1000);
    }

    private SectorService.CompanyInfo info(Stock stock) {
        return new SectorService.CompanyInfo(stock.getCode(), stock.getMarket(), stock.getName(),
                "10000", 100, BigDecimal.ONE, 10000, 10000, 10000, 200,
                10000000L, 1000L, BigDecimal.TEN, BigDecimal.ONE, 1000L, "미제공",
                "KIS_REST", "2026-12-02T03:00:00Z");
    }
}
