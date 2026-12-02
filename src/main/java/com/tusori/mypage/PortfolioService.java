package com.tusori.mypage;

import com.tusori.stock.StockQuote;
import com.tusori.stock.StockQuoteService;
import com.tusori.trade.Holding;
import com.tusori.trade.Trade;
import com.tusori.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PortfolioService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final PortfolioSnapshot snapshots;
    private final StockQuoteService quotes;

    public MyPage mypage(Long userId) {
        var snapshot = snapshots.read(userId);
        Map<String, StockQuote> prices = new HashMap<>();

        List<Position> positions = snapshot.positions().stream().map(holding -> {
            StockQuote quote = quote(prices, holding.getStockCode());
            long value = Math.multiplyExact(quote.price(), holding.getQuantity());
            long profit = Math.subtractExact(value, holding.getTotalCost());
            long days = ChronoUnit.DAYS.between(holding.getPurchasedAt().atZone(SEOUL).toLocalDate(),
                    LocalDate.now(SEOUL));
            return new Position(snapshot.name(holding.getStockCode()), holding.getTotalCost(),
                    Long.toString(quote.price()), holding.averagePurchase(), holding.getQuantity(),
                    days, profit, rate(profit, holding.getTotalCost()), value);
        }).toList();

        List<Interest> interests = snapshot.bookmarks().stream().map(item -> {
            String code = item.getStockCode();
            StockQuote q = quote(prices, code);
            var profile = snapshot.profiles().get(code);
            var daily = snapshot.prices().get(code);
            return new Interest(code, snapshot.name(code), profile == null ? "미분류" : profile.getIndustry(),
                    Long.toString(q.price()), q.change(), q.changeRate(), q.open(), q.high(), q.low(), q.volume(),
                    daily == null ? "미제공" : daily.getMarketCap(), daily == null ? null : daily.getBaseDate());
        }).toList();

        History history = history(snapshot);
        long investedValue = positions.stream().mapToLong(Position::market_value).reduce(0L, Math::addExact);
        return new MyPage(userInfo(snapshot.user(), investedValue), interests, history.sells(),
                history.buys(), positions);
    }

    public HomeUser home(Long userId) {
        var snapshot = snapshots.read(userId);
        Map<String, StockQuote> prices = new HashMap<>();
        long investedValue = 0;
        List<HomeStock> holdings = new ArrayList<>();
        for (Holding holding : snapshot.positions()) {
            StockQuote q = quote(prices, holding.getStockCode());
            investedValue = Math.addExact(investedValue, Math.multiplyExact(q.price(), holding.getQuantity()));
            holdings.add(new HomeStock(snapshot.name(holding.getStockCode()), Long.toString(q.price()),
                    q.change(), q.changeRate(), q.volume()));
        }
        return new HomeUser(new UserData(userInfo(snapshot.user(), investedValue), List.of(holdings)));
    }

    private UserInfo userInfo(User user, long investedValue) {
        return new UserInfo(user.getId(), user.getNickname(), user.getEmail(),
                Math.addExact(user.getAssets(), investedValue), user.getAssets(), investedValue);
    }

    private StockQuote quote(Map<String, StockQuote> prices, String code) {
        return prices.computeIfAbsent(code, quotes::getQuote);
    }

    private History history(PortfolioSnapshot.Snapshot snapshot) {
        Map<String, Holding> running = new HashMap<>();
        List<TradeRecord> buys = new ArrayList<>();
        List<TradeRecord> sells = new ArrayList<>();

        for (Trade trade : snapshot.history()) {
            String code = trade.getStockCode();
            Holding position = running.computeIfAbsent(code, key -> new Holding(trade.getUserId(), key));
            long profit = 0;
            long cost = trade.getTotalAmount();
            if (trade.getSide() == Trade.Side.BUY) {
                position.buy(trade.getQuantity(), cost);
            } else {
                long before = position.getTotalCost();
                position.sell(trade.getQuantity());
                cost = before - position.getTotalCost();
                profit = Math.subtractExact(trade.getTotalAmount(), cost);
            }
            String date = trade.getTradedAt().atZone(SEOUL).toLocalDate().toString();
            TradeRecord row = new TradeRecord(snapshot.name(code), date, date, trade.getPrice(),
                    trade.getQuantity(), rate(profit, cost), profit);
            (trade.getSide() == Trade.Side.BUY ? buys : sells).add(row);
        }

        Collections.reverse(buys);
        Collections.reverse(sells);
        return new History(buys, sells);
    }

    private BigDecimal rate(long profit, long cost) {
        return cost == 0 ? BigDecimal.ZERO : BigDecimal.valueOf(profit)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(cost), 2, RoundingMode.HALF_UP);
    }

    public record UserInfo(Long user_id, String nickname, String email, long assets,
                           long available_assets, long invested_value) {}
    public record Position(String name, long purchase, String close, long average_price,
                           long my_quantity, long retention_date, long valuation,
                           BigDecimal valuation_rate, long market_value) {}
    public record Interest(String Code, String Name, String Sector, String Close, long Changes,
                           BigDecimal ChagesRatio, long Open, long High, long Low, long Volume, Object Marcap, LocalDate marcap_date) {}
    public record TradeRecord(String name, String sell_or_buy_date, String record_date,
                              long contract_price, long quantity, BigDecimal proceeds_rate, long proceeds) {}
    private record History(List<TradeRecord> buys, List<TradeRecord> sells) {}
    public record MyPage(UserInfo user_info, List<Interest> interest_stocks, List<TradeRecord> sell_records,
                         List<TradeRecord> buy_records, List<Position> save_stocks) {}
    public record HomeStock(String Name, String Close, long Changes, BigDecimal ChagesRatio, long Volume) {}
    public record UserData(UserInfo user, List<List<HomeStock>> save_stocks) {}
    public record HomeUser(UserData user_data) {}
}
