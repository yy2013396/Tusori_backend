package com.yujeong.tusori.mypage;

import com.yujeong.tusori.notification.NotificationRepository;
import com.yujeong.tusori.stock.Stock;
import com.yujeong.tusori.stock.StockRepository;
import com.yujeong.tusori.trade.*;
import com.yujeong.tusori.user.User;
import com.yujeong.tusori.user.UserRepository;
import com.yujeong.tusori.watchlist.Watchlist;
import com.yujeong.tusori.watchlist.WatchlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PortfolioSnapshot {

    private final UserRepository users;
    private final HoldingRepository holdings;
    private final TradeRepository trades;
    private final WatchlistRepository watchlists;
    private final StockRepository stocks;
    private final NotificationRepository notifications;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Snapshot read(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다."));
        List<Holding> positions = holdings.findByUserId(userId);
        List<Trade> history = trades.findByUserIdOrderByIdAsc(userId);
        List<Watchlist> bookmarks = watchlists.findByUserIdOrderByCreatedAtDescIdDesc(userId);

        Set<String> codes = new HashSet<>();
        positions.forEach(item -> codes.add(item.getStockCode()));
        history.forEach(item -> codes.add(item.getStockCode()));
        bookmarks.forEach(item -> codes.add(item.getStockCode()));

        Map<String, Stock> catalog = stocks.findAllById(codes).stream()
                .collect(Collectors.toMap(Stock::getCode, Function.identity()));
        return new Snapshot(user, positions, history, bookmarks, catalog);
    }

    @Transactional
    public void reset(Long userId) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다."));
        holdings.deleteAll(holdings.findByUserId(userId));
        trades.deleteAll(trades.findByUserIdOrderByIdAsc(userId));
        notifications.deleteByUserId(userId);
        user.resetAssets();
    }

    public record Snapshot(User user, List<Holding> positions, List<Trade> history,
                           List<Watchlist> bookmarks, Map<String, Stock> catalog) {
        public String name(String code) {
            Stock stock = catalog.get(code);
            return stock == null ? code : stock.getName();
        }
    }
}
