package com.yujeong.tusori.mypage;

import com.yujeong.tusori.stock.*;
import com.yujeong.tusori.trade.*;
import com.yujeong.tusori.user.*;
import com.yujeong.tusori.watchlist.WatchlistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@SpringBootTest
class PortfolioServiceTest {

    private static final String CODE = "000660";

    @Autowired
    private PortfolioService service;
    @Autowired
    private PortfolioSnapshot snapshots;
    @Autowired
    private TradeTransaction transactions;
    @Autowired
    private UserRepository users;
    @Autowired
    private StockRepository stocks;
    @Autowired
    private WatchlistService watchlists;

    @MockitoBean
    private StockQuoteService quotes;

    private Long userId;
    private Long otherId;
    private boolean createdStock;

    @BeforeEach
    void setUp() {
        userId = newUser();
        otherId = newUser();
        if (!stocks.existsById(CODE)) {
            stocks.saveAndFlush(new Stock(CODE, "SK하이닉스", "KOSPI", null, LocalDate.of(2026, 12, 1)));
            createdStock = true;
        }
        when(quotes.getQuote(CODE)).thenReturn(new StockQuote(CODE, 150_000L, 1000,
                new BigDecimal("0.67"), 149000, 151000, 148000, 100, Instant.now(), "KIS_REST"));
    }

    @AfterEach
    void tearDown() {
        for (Long id : new Long[]{userId, otherId}) {
            if (id != null) {
                snapshots.reset(id);
                if (!watchlists.findAll(id).isEmpty()) {
                    watchlists.remove(id, CODE);
                }
                users.deleteById(id);
            }
        }
        if (createdStock) {
            stocks.deleteById(CODE);
        }
    }

    @Test
    void 총자산과평가손익및실현손익을계산하고같은종목시세는한번만조회한다() {
        transactions.execute(userId, CODE, 2, 100_000L, Trade.Side.BUY);
        transactions.execute(userId, CODE, 1, 130_000L, Trade.Side.BUY);
        transactions.execute(userId, CODE, 1, 120_000L, Trade.Side.SELL);
        watchlists.add(userId, CODE);

        var result = service.mypage(userId);
        assertThat(result.user_info().available_assets()).isEqualTo(9_790_000L);
        assertThat(result.user_info().assets()).isEqualTo(10_090_000L);
        assertThat(result.save_stocks()).singleElement().satisfies(position -> {
            assertThat(position.purchase()).isEqualTo(220_000L);
            assertThat(position.my_quantity()).isEqualTo(2);
            assertThat(position.average_price()).isEqualTo(110_000L);
            assertThat(position.valuation()).isEqualTo(80_000L);
            assertThat(position.valuation_rate()).isEqualByComparingTo("36.36");
        });
        assertThat(result.sell_records()).singleElement().satisfies(sell -> {
            assertThat(sell.proceeds()).isEqualTo(10_000L);
            assertThat(sell.proceeds_rate()).isEqualByComparingTo("9.09");
        });
        assertThat(result.buy_records()).hasSize(2);
        assertThat(result.interest_stocks()).singleElement().satisfies(item -> {
            assertThat(item.Code()).isEqualTo(CODE);
            assertThat(item.Close()).isEqualTo("150000");
        });
        verify(quotes, times(1)).getQuote(CODE);
    }

    @Test
    void 초기화는본인의거래와보유주식만삭제하고관심종목과회원정보는유지한다() {
        transactions.execute(userId, CODE, 2, 100_000L, Trade.Side.BUY);
        transactions.execute(otherId, CODE, 1, 100_000L, Trade.Side.BUY);
        watchlists.add(userId, CODE);

        snapshots.reset(userId);
        var reset = snapshots.read(userId);
        assertThat(reset.user().getAssets()).isEqualTo(10_000_000L);
        assertThat(reset.positions()).isEmpty();
        assertThat(reset.history()).isEmpty();
        assertThat(reset.bookmarks()).hasSize(1);
        assertThat(snapshots.read(otherId).positions()).hasSize(1);
        assertThat(snapshots.read(otherId).history()).hasSize(1);
    }

    @Test
    void 홈화면은보유주식만중첩배열로반환한다() {
        transactions.execute(userId, CODE, 2, 100_000L, Trade.Side.BUY);
        var home = service.home(userId).user_data();

        assertThat(home.save_stocks()).hasSize(1);
        assertThat(home.save_stocks().get(0)).singleElement().satisfies(stock ->
                assertThat(stock.Close()).isEqualTo("150000"));
        assertThat(home.user().assets()).isEqualTo(10_100_000L);
    }

    @Test
    void 없는회원의정보조회와초기화를거부한다() {
        assertThatThrownBy(() -> service.mypage(Long.MAX_VALUE))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> snapshots.reset(Long.MAX_VALUE))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(quotes);
    }

    private Long newUser() {
        return users.saveAndFlush(new User(
                ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE), null, "투자내역 테스트")).getId();
    }
}
