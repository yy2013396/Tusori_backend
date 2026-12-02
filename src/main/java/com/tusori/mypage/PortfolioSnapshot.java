package com.tusori.mypage;

import com.tusori.notification.NotificationRepository;
import com.tusori.sector.CompanyProfile;
import com.tusori.sector.CompanyProfileRepository;
import com.tusori.sector.DailyPrice;
import com.tusori.sector.DailyPriceRepository;
import com.tusori.stock.Stock;
import com.tusori.stock.StockRepository;
import com.tusori.trade.*;
import com.tusori.user.User;
import com.tusori.user.UserRepository;
import com.tusori.watchlist.Watchlist;
import com.tusori.watchlist.WatchlistRepository;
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
    private final CompanyProfileRepository profiles;
    private final DailyPriceRepository prices;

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
        List<String> interestCodes = bookmarks.stream().map(Watchlist::getStockCode).toList();
        Map<String, CompanyProfile> companyProfiles = profiles.findAllById(interestCodes).stream()
                .collect(Collectors.toMap(CompanyProfile::getCode, Function.identity()));
        Map<String, DailyPrice> dailyPrices = prices.findAllById(interestCodes).stream()
                .collect(Collectors.toMap(DailyPrice::getCode, Function.identity()));
        return new Snapshot(user, positions, history, bookmarks, catalog, companyProfiles, dailyPrices);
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
                           List<Watchlist> bookmarks, Map<String, Stock> catalog,
                           Map<String, CompanyProfile> profiles, Map<String, DailyPrice> prices) {
        public String name(String code) {
            Stock stock = catalog.get(code);
            return stock == null ? code : stock.getName();
        }
    }
}
