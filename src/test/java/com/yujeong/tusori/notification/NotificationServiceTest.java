package com.yujeong.tusori.notification;

import com.yujeong.tusori.mypage.PortfolioSnapshot;
import com.yujeong.tusori.trade.Trade;
import com.yujeong.tusori.trade.TradeRepository;
import com.yujeong.tusori.trade.TradeTransaction;
import com.yujeong.tusori.user.User;
import com.yujeong.tusori.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class NotificationServiceTest {

    private static final String CODE = "005930";

    @Autowired
    private NotificationService service;
    @Autowired
    private TradeTransaction transactions;
    @Autowired
    private TradeRepository trades;
    @Autowired
    private UserRepository users;
    @Autowired
    private PortfolioSnapshot snapshots;
    @Autowired
    private TransactionTemplate template;

    private Long userId;
    private Long otherId;

    @BeforeEach
    void setUp() {
        userId = newUser();
        otherId = newUser();
    }

    @AfterEach
    void tearDown() {
        for (Long id : new Long[]{userId, otherId}) {
            if (id != null) {
                snapshots.reset(id);
                users.deleteById(id);
            }
        }
    }

    @Test
    void 매수와매도체결시알림이저장되고최신순으로조회된다() {
        transactions.execute(userId, CODE, 2, 100_000L, Trade.Side.BUY);
        transactions.execute(userId, CODE, 1, 120_000L, Trade.Side.SELL);

        var history = service.history(userId);
        assertThat(history).hasSize(2);
        assertThat(history.get(0).content()).contains("1주 매도 체결");
        assertThat(history.get(1).content()).contains("2주 매수 체결");
        assertThat(history).allSatisfy(item -> {
            assertThat(item.read()).isFalse();
            assertThat(item.createdAt()).isNotNull();
        });
        assertThat(service.status(userId).unreadCount()).isEqualTo(2);
    }

    @Test
    void 거래가실패하면알림이생성되지않는다() {
        assertThatThrownBy(() -> transactions.execute(userId, CODE, 101, 100_000L, Trade.Side.BUY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.history(userId)).isEmpty();
        assertThat(trades.findByUserIdOrderByIdAsc(userId)).isEmpty();
    }

    @Test
    void 트랜잭션롤백시체결내역과알림및잔액을함께복구한다() {
        template.executeWithoutResult(status -> {
            transactions.execute(userId, CODE, 2, 100_000L, Trade.Side.BUY);
            assertThat(service.history(userId)).hasSize(1);
            status.setRollbackOnly();
        });

        assertThat(service.history(userId)).isEmpty();
        assertThat(trades.findByUserIdOrderByIdAsc(userId)).isEmpty();
        assertThat(snapshots.read(userId).positions()).isEmpty();
        assertThat(users.findById(userId).orElseThrow().getAssets()).isEqualTo(10_000_000L);
    }

    @Test
    void 본인의알림만읽음처리하고다른회원의접근을거절한다() {
        transactions.execute(userId, CODE, 1, 100_000L, Trade.Side.BUY);
        Long id = service.history(userId).get(0).id();

        assertThat(service.history(otherId)).isEmpty();
        assertThatThrownBy(() -> service.markRead(otherId, id))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        assertThat(service.markRead(userId, id).read()).isTrue();
        assertThat(service.markRead(userId, id).read()).isTrue();
        assertThat(service.status(userId).unreadCount()).isZero();
        assertThat(service.history(userId)).singleElement().satisfies(item -> assertThat(item.read()).isTrue());
    }

    @Test
    void 투자초기화시본인의체결알림만삭제한다() {
        transactions.execute(userId, CODE, 1, 100_000L, Trade.Side.BUY);
        transactions.execute(otherId, CODE, 1, 100_000L, Trade.Side.BUY);

        snapshots.reset(userId);

        assertThat(service.history(userId)).isEmpty();
        assertThat(service.history(otherId)).hasSize(1);
    }

    private Long newUser() {
        return users.saveAndFlush(new User(
                ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE),
                null, "알림 테스트")).getId();
    }
}
