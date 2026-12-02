package com.yujeong.tusori.watchlist;

import com.yujeong.tusori.stock.Stock;
import com.yujeong.tusori.stock.StockRepository;
import com.yujeong.tusori.user.User;
import com.yujeong.tusori.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class WatchlistServiceTest {

    private static final String CODE = "005930";

    @Autowired
    private WatchlistService service;
    @Autowired
    private WatchlistRepository watchlists;
    @Autowired
    private UserRepository users;
    @Autowired
    private StockRepository stocks;

    private Long firstUser;
    private Long secondUser;
    private boolean createdStock;

    @BeforeEach
    void setUp() {
        firstUser = newUser();
        secondUser = newUser();
        if (!stocks.existsById(CODE)) {
            stocks.saveAndFlush(new Stock(CODE, "삼성전자", "KOSPI", null, LocalDate.of(2026, 12, 1)));
            createdStock = true;
        }
    }

    @AfterEach
    void tearDown() {
        for (Long id : new Long[]{firstUser, secondUser}) {
            if (id != null) {
                watchlists.deleteAll(watchlists.findByUserIdOrderByCreatedAtDescIdDesc(id));
                users.deleteById(id);
            }
        }
        if (createdStock) {
            stocks.deleteById(CODE);
        }
    }

    @Test
    void 같은종목을다시등록해도기존등록정보를반환한다() {
        var first = service.add(firstUser, CODE);
        var second = service.add(firstUser, CODE);

        assertThat(first.interest_id()).isNotNull();
        assertThat(second).isEqualTo(first);
        assertThat(service.findAll(firstUser)).containsExactly(first);
    }

    @Test
    void 다른회원의관심종목은조회하거나삭제할수없다() {
        var saved = service.add(firstUser, CODE);

        assertThat(service.findAll(secondUser)).isEmpty();
        assertThatThrownBy(() -> service.remove(secondUser, CODE))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        var other = service.add(secondUser, CODE);
        assertThat(other.interest_id()).isNotEqualTo(saved.interest_id());
        assertThat(service.remove(secondUser, CODE)).isEqualTo(other);
        assertThat(service.findAll(secondUser)).isEmpty();
        assertThat(service.findAll(firstUser)).containsExactly(saved);
    }

    @Test
    void 미등록종목과없는회원은거부한다() {
        assertThatThrownBy(() -> service.add(firstUser, "ZZZZZZ"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.add(Long.MAX_VALUE, CODE))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(service.findAll(firstUser)).isEmpty();
    }

    @Test
    void 동시에같은종목을등록해도한건만저장된다() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<WatchlistService.Bookmark> request = () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("동시 요청 시작 실패");
            }
            return service.add(firstUser, CODE);
        };
        try {
            var first = executor.submit(request);
            var second = executor.submit(request);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var saved = first.get(20, TimeUnit.SECONDS);
            assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo(saved);
            assertThat(service.findAll(firstUser)).containsExactly(saved);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private Long newUser() {
        return users.saveAndFlush(new User(
                ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE),
                null, "관심종목 테스트")).getId();
    }
}
