package com.tusori;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tusori.auth.KakaoClient;
import com.tusori.market.*;
import com.tusori.mypage.PortfolioSnapshot;
import com.tusori.sector.*;
import com.tusori.stock.*;
import com.tusori.user.UserRepository;
import com.tusori.watchlist.WatchlistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"jwt.secret=integration-test-key-not-for-production-123456",
        "app.cors.allowed-origins=http://localhost:3000"})
@AutoConfigureMockMvc
class InvestmentFlowTest {

    private static final String CODE = "989099";
    private static final String SECTOR = "통합테스트업종";
    private static final String NAME = "통합테스트종목";
    private static final LocalDate DATE = LocalDate.of(2026, 12, 1);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private UserRepository users;
    @Autowired
    private StockRepository stocks;
    @Autowired
    private CompanyProfileRepository profiles;
    @Autowired
    private DailyPriceRepository prices;
    @Autowired
    private PortfolioSnapshot snapshots;
    @Autowired
    private WatchlistService watchlists;

    @MockitoBean
    private KakaoClient kakao;
    @MockitoBean
    private KisClient kis;
    @MockitoBean
    private CompanyQuoteClient companyQuotes;
    @MockitoBean
    private KisMarketClient market;
    @MockitoBean
    private KonexMarketClient konex;
    @MockitoBean
    private ExchangeRateClient exchange;

    private long kakaoId;
    private long otherKakaoId;
    private long currentPrice;

    @BeforeEach
    void prepare() {
        kakaoId = ThreadLocalRandom.current().nextLong(1000000, Long.MAX_VALUE);
        otherKakaoId = kakaoId - 1;
        currentPrice = 100_000L;
        stocks.saveAndFlush(new Stock(CODE, NAME, "KOSPI", null, DATE));
        profiles.saveAndFlush(new CompanyProfile(CODE, SECTOR, "2024-01-01", "12", "대표", "", "서울"));
        prices.saveAndFlush(new DailyPrice(CODE, DATE, 100000, 0, BigDecimal.ZERO,
                100000, 100000, 100000, 1000, 1000000, 100000000000L));

        when(kakao.login("first-code")).thenReturn(new KakaoClient.KakaoUser(kakaoId,
                new KakaoClient.KakaoAccount("integration@example.test", new KakaoClient.Profile("투설이")), null));
        when(kakao.login("other-code")).thenReturn(new KakaoClient.KakaoUser(otherKakaoId, null,
                new KakaoClient.Properties("다른회원")));
        when(kis.getQuote(CODE)).thenAnswer(invocation -> new StockQuote(CODE, currentPrice, 0,
                BigDecimal.ZERO, currentPrice, currentPrice, currentPrice, 1000, Instant.now(), "KIS_REST"));
        when(companyQuotes.current(any(Stock.class))).thenAnswer(invocation -> {
            Stock stock = invocation.getArgument(0);
            return new SectorService.CompanyInfo(stock.getCode(), stock.getMarket(), stock.getName(),
                    Long.toString(currentPrice), 0, BigDecimal.ZERO, currentPrice, currentPrice, currentPrice,
                    1000, 100000000000L, 1000000L, BigDecimal.TEN, BigDecimal.ONE, 10000L,
                    "미제공", "KIS_REST", Instant.now().toString());
        });
        var index = new MarketData.Index(new BigDecimal("2500"), BigDecimal.ZERO, BigDecimal.ZERO);
        var rank = List.of(new MarketData.RankedStock(NAME, "100000", 0, BigDecimal.ZERO, 1000));
        when(market.index(anyString())).thenReturn(index);
        when(market.volumeRank(anyString())).thenReturn(rank);
        when(konex.latest()).thenReturn(new MarketData.DailyRank(DATE, List.of()));
        when(exchange.latest()).thenReturn(new MarketData.ExchangeRate(
                new BigDecimal("1400"), BigDecimal.ZERO, BigDecimal.ZERO, DATE));
    }

    @AfterEach
    void cleanUp() {
        for (long id : new long[]{kakaoId, otherKakaoId}) {
            users.findByKakaoId(id).ifPresent(user -> {
                snapshots.reset(user.getId());
                if (!watchlists.findAll(user.getId()).isEmpty()) {
                    watchlists.remove(user.getId(), CODE);
                }
                users.deleteById(user.getId());
            });
        }
        prices.deleteById(CODE);
        profiles.deleteById(CODE);
        stocks.deleteById(CODE);
    }

    @Test
    void 로그인부터매수매도알림초기화까지연결한다() throws Exception {
        String token = login("first-code");
        String other = login("other-code");

        mvc.perform(get("/springboot/notification/").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get("/fastapi/home"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.kospi.Close").value(2500))
                .andExpect(jsonPath("$.usdkrw_data.close_price").value(1400));
        mvc.perform(get("/fastapi/sic"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.KOSPI").isArray());
        mvc.perform(get("/fastapi/sic/{sector}", SECTOR))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].Code").value(CODE));
        mvc.perform(get("/fastapi/sic/{sector}/{name}", SECTOR, NAME))
                .andExpect(status().isOk()).andExpect(jsonPath("$.company_info.Code").value(CODE))
                .andExpect(jsonPath("$.company_content[0].Industry").value(SECTOR));

        mvc.perform(post("/fastapi/sic/{sector}/{code}", SECTOR, CODE).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(CODE));

        mvc.perform(post("/springboot/sic/buy").param("code", CODE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.available_assets").value(9800000))
                .andExpect(jsonPath("$.data.average_purchase").value(100000))
                .andExpect(jsonPath("$.data.reserves").value(2));

        currentPrice = 120_000L;
        mvc.perform(get("/fastapi/home/user").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user_data.user.assets").value(10040000))
                .andExpect(jsonPath("$.user_data.save_stocks[0][0].Name").value(NAME));
        mvc.perform(get("/fastapi/mypage").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.save_stocks[0].valuation").value(40000))
                .andExpect(jsonPath("$.interest_stocks[0].Code").value(CODE))
                .andExpect(jsonPath("$.interest_stocks[0].Sector").value(SECTOR))
                .andExpect(jsonPath("$.interest_stocks[0].Marcap").value(100000000000L));

        mvc.perform(post("/springboot/sic/sell").param("code", CODE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.available_assets").value(9920000))
                .andExpect(jsonPath("$.data.reserves").value(1));

        mvc.perform(post("/springboot/sic/sell").param("code", CODE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":2}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/fastapi/mypage").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sell_records[0].proceeds").value(20000))
                .andExpect(jsonPath("$.save_stocks[0].my_quantity").value(1));

        String history = mvc.perform(get("/springboot/notification/history").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].read").value(false)).andReturn().getResponse().getContentAsString();
        long notificationId = mapper.readTree(history).get(0).path("id").asLong();

        mvc.perform(patch("/springboot/notification/{id}/read", notificationId).header("Authorization", other))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/springboot/notification/{id}/read", notificationId).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));
        mvc.perform(get("/fastapi/mypage").header("Authorization", other))
                .andExpect(status().isOk()).andExpect(jsonPath("$.save_stocks").isEmpty())
                .andExpect(jsonPath("$.user_info.assets").value(10000000));

        mvc.perform(delete("/springboot/user").header("Authorization", token))
                .andExpect(status().isOk());
        mvc.perform(get("/fastapi/mypage").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user_info.assets").value(10000000))
                .andExpect(jsonPath("$.save_stocks").isEmpty()).andExpect(jsonPath("$.buy_records").isEmpty())
                .andExpect(jsonPath("$.sell_records").isEmpty()).andExpect(jsonPath("$.interest_stocks.length()").value(1));
        mvc.perform(get("/springboot/notification/history").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/fastapi/sic/{sector}/{code}", SECTOR, CODE).header("Authorization", token))
                .andExpect(status().isOk());
        mvc.perform(get("/fastapi/mypage").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.interest_stocks").isEmpty());
    }

    @Test
    void 인증없이개인정보와주문에접근할수없다() throws Exception {
        mvc.perform(get("/fastapi/mypage")).andExpect(status().isUnauthorized());
        mvc.perform(get("/fastapi/home/user").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/springboot/sic/buy").param("code", CODE)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":1}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/springboot/user")).andExpect(status().isUnauthorized());
    }

    @Test
    void 허용된출처의사전요청만통과하고주문재시도는한번만체결한다() throws Exception {
        mvc.perform(options("/springboot/sic/buy")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
        mvc.perform(options("/springboot/sic/buy")
                        .header("Origin", "https://untrusted.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());

        String token = login("first-code");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/springboot/sic/buy").param("code", CODE)
                            .header("Authorization", token).header("Idempotency-Key", "request-1")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":2}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.available_assets").value(9800000))
                    .andExpect(jsonPath("$.data.reserves").value(2));
        }
        mvc.perform(get("/springboot/notification/").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.unreadCount").value(1));
        mvc.perform(post("/springboot/sic/buy").param("code", CODE)
                        .header("Authorization", token).header("Idempotency-Key", "request-1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":1,\"amount\":3}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value("ERROR"));
        mvc.perform(post("/springboot/sic/buy").param("code", CODE)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value("ERROR"));
    }

    private String login(String code) throws Exception {
        String response = mvc.perform(post("/springboot/user/kakao").param("code", code))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.accessToken").isString())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(response).path("data").path("accessToken").asText();
    }
}
