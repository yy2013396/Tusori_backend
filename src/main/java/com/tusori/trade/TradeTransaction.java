package com.tusori.trade;

import com.tusori.notification.Notification;
import com.tusori.notification.NotificationRepository;
import com.tusori.stock.Stock;
import com.tusori.stock.StockRepository;
import com.tusori.user.User;
import com.tusori.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TradeTransaction {

    private final UserRepository userRepository;
    private final HoldingRepository holdingRepository;
    private final TradeRepository tradeRepository;
    private final NotificationRepository notifications;
    private final StockRepository stocks;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TradeService.TradeResult execute(Long userId, String code, long amount, long price, Trade.Side side) {
        return execute(userId, code, amount, price, side, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TradeService.TradeResult execute(Long userId, String code, long amount, long price, Trade.Side side,
                                            String requestKey) {
        if (amount <= 0 || price <= 0) {
            throw new IllegalArgumentException("거래 수량과 가격을 확인해주세요.");
        }
        long totalAmount = Math.multiplyExact(price, amount);

        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다."));

        if (requestKey != null) {
            var previous = tradeRepository.findByUserIdAndRequestKey(userId, requestKey);
            if (previous.isPresent()) {
                return previous.get().replay(code, amount, side);
            }
        }

        Holding holding = holdingRepository.findByUserIdAndStockCode(userId, code)
                .orElse(null);

        if (side == Trade.Side.BUY) {
            user.debit(totalAmount);
            if (holding == null) {
                holding = new Holding(userId, code);
            }
            holding.buy(amount, totalAmount);
            holdingRepository.save(holding);
        } else {
            if (holding == null) {
                throw new IllegalArgumentException("보유 수량이 부족합니다.");
            }
            holding.sell(amount);
            user.credit(totalAmount);
            if (holding.getQuantity() == 0) {
                holdingRepository.delete(holding);
            }
        }

        var result = new TradeService.TradeResult(user.getAssets(), holding.averagePurchase(),
                holding.getQuantity(), price);
        Trade trade = new Trade(userId, code, side, amount, price, totalAmount);
        if (requestKey != null) {
            trade.recordRequest(requestKey, result);
        }
        tradeRepository.save(trade);

        String name = stocks.findById(code).map(Stock::getName).orElse(code);
        String action = side == Trade.Side.BUY ? "매수" : "매도";
        notifications.save(new Notification(userId, name + " " + amount + "주 " + action + " 체결"));
        return result;
    }
}
