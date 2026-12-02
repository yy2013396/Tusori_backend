package com.tusori.trade;

import com.tusori.notification.NotificationRepository;
import com.tusori.stock.StockQuote;
import com.tusori.stock.StockQuoteService;
import com.tusori.user.User;
import com.tusori.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest
class TradeServiceTest {

    private static final String CODE = "005930";

    @Autowired
    private TradeService service;
    @Autowired
    private UserRepository users;
    @Autowired
    private HoldingRepository holdings;
    @Autowired
    private TradeRepository trades;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private NotificationRepository notifications;

    @MockitoBean
    private StockQuoteService quoteService;

    private Long userId;

    @BeforeEach
    void setUp() {
        userId = users.saveAndFlush(new User(
                ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE), null, "거래 테스트")).getId();
        setPrice(100_000L);
    }

    @AfterEach
    void tearDown() {
        if (userId != null) {
            trades.deleteAll(trades.findByUserIdOrderByTradedAtDesc(userId));
            holdings.deleteAll(holdings.findByUserId(userId));
            notifications.deleteAll(notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId));
            users.deleteById(userId);
        }
    }

    @Test
    void 매수금액과보유수량을반영하고추가매수시평균단가를계산한다() {
        var first = service.order(userId, CODE, 2, Trade.Side.BUY);
        assertThat(first.available_assets()).isEqualTo(9_800_000L);
        assertThat(first.reserves()).isEqualTo(2);
        assertThat(first.executed_price()).isEqualTo(100_000L);

        setPrice(130_000L);
        var second = service.order(userId, CODE, 1, Trade.Side.BUY);
        assertThat(second.available_assets()).isEqualTo(9_670_000L);
        assertThat(second.average_purchase()).isEqualTo(110_000L);
        assertThat(second.reserves()).isEqualTo(3);
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(2);
    }

    @Test
    void 일부매도후잔여수량을유지하고전량매도하면보유주식을삭제한다() {
        service.order(userId, CODE, 3, Trade.Side.BUY);
        setPrice(120_000L);

        var partial = service.order(userId, CODE, 1, Trade.Side.SELL);
        assertThat(partial.available_assets()).isEqualTo(9_820_000L);
        assertThat(partial.reserves()).isEqualTo(2);
        assertThat(partial.average_purchase()).isEqualTo(100_000L);

        var full = service.order(userId, CODE, 2, Trade.Side.SELL);
        assertThat(full.available_assets()).isEqualTo(10_060_000L);
        assertThat(full.reserves()).isZero();
        assertThat(full.average_purchase()).isZero();
        assertThat(holdings.findByUserId(userId)).isEmpty();
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(3);
    }

    @Test
    void 잔액이부족하면거래내역을저장하지않는다() {
        assertThatThrownBy(() -> service.order(userId, CODE, 101, Trade.Side.BUY))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(users.findById(userId).orElseThrow().getAssets()).isEqualTo(10_000_000L);
        assertThat(holdings.findByUserId(userId)).isEmpty();
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).isEmpty();
    }

    @Test
    void 보유수량을초과한매도를거부한다() {
        service.order(userId, CODE, 2, Trade.Side.BUY);
        assertThatThrownBy(() -> service.order(userId, CODE, 3, Trade.Side.SELL))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(holdings.findByUserIdAndStockCode(userId, CODE).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(users.findById(userId).orElseThrow().getAssets()).isEqualTo(9_800_000L);
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(1);
    }

    @Test
    void 매도중잔액계산에실패하면보유수량변경도롤백한다() {
        service.order(userId, CODE, 2, Trade.Side.BUY);
        jdbcTemplate.update("UPDATE users SET assets = ? WHERE id = ?", Long.MAX_VALUE, userId);

        assertThatThrownBy(() -> service.order(userId, CODE, 1, Trade.Side.SELL))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(holdings.findByUserIdAndStockCode(userId, CODE).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(users.findById(userId).orElseThrow().getAssets()).isEqualTo(Long.MAX_VALUE);
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(1);
    }

    @Test
    void 오래된시세로주문하지않는다() {
        when(quoteService.getQuote(CODE)).thenReturn(quote(100_000L, Instant.now().minusSeconds(60)));
        assertThatThrownBy(() -> service.order(userId, CODE, 1, Trade.Side.BUY))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).isEmpty();
    }

    @Test
    void 동시매수요청이잔액을초과하면한건만체결된다() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> order = () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("동시 주문 시작 실패");
            }
            try {
                service.order(userId, CODE, 60, Trade.Side.BUY);
                return true;
            } catch (ResponseStatusException e) {
                if (e.getStatusCode() == HttpStatus.BAD_REQUEST
                        && "투자금이 부족합니다.".equals(e.getReason())) {
                    return false;
                }
                throw e;
            }
        };
        try {
            Future<Boolean> first = executor.submit(order);
            Future<Boolean> second = executor.submit(order);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
            assertThat(users.findById(userId).orElseThrow().getAssets()).isEqualTo(4_000_000L);
            assertThat(holdings.findByUserIdAndStockCode(userId, CODE).orElseThrow().getQuantity()).isEqualTo(60);
            assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void 동시재요청도같은키로한번만체결하고기존응답을반환한다() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<TradeService.TradeResult> order = () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("동시 주문 시작 실패");
            }
            return service.order(userId, CODE, 2, Trade.Side.BUY, "order-123");
        };
        try {
            var first = executor.submit(order);
            var second = executor.submit(order);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var result = first.get(20, TimeUnit.SECONDS);
            assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo(result);
            assertThat(result.available_assets()).isEqualTo(9_800_000L);
            assertThat(holdings.findByUserIdAndStockCode(userId, CODE).orElseThrow().getQuantity()).isEqualTo(2);
            assertThat(trades.findByUserIdOrderByTradedAtDesc(userId)).hasSize(1);
            assertThat(notifications.findByUserIdOrderByCreatedAtDescIdDesc(userId)).hasSize(1);

            when(quoteService.getQuote(CODE)).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));
            assertThat(service.order(userId, CODE, 2, Trade.Side.BUY, "order-123")).isEqualTo(result);
            assertThatThrownBy(() -> service.order(userId, CODE, 3, Trade.Side.BUY, "order-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private void setPrice(long price) {
        when(quoteService.getQuote(CODE)).thenAnswer(invocation -> quote(price, Instant.now()));
    }

    private StockQuote quote(long price, Instant receivedAt) {
        return new StockQuote(CODE, price, 0, BigDecimal.ZERO,
                price, price, price, 100, receivedAt, "KIS_REST");
    }
}
