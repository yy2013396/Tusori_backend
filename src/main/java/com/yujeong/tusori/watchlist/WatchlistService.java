package com.yujeong.tusori.watchlist;

import com.yujeong.tusori.stock.StockRepository;
import com.yujeong.tusori.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WatchlistService {

    private final WatchlistRepository watchlists;
    private final UserRepository users;
    private final StockRepository stocks;

    @Transactional
    public Bookmark add(Long userId, String code) {
        validateCode(code);
        lockUser(userId);
        if (!stocks.existsById(code)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "등록되지 않은 종목입니다.");
        }
        Watchlist watchlist = watchlists.findByUserIdAndStockCode(userId, code)
                .orElseGet(() -> watchlists.save(new Watchlist(userId, code)));
        return toBookmark(watchlist);
    }

    @Transactional
    public Bookmark remove(Long userId, String code) {
        validateCode(code);
        lockUser(userId);
        Watchlist watchlist = watchlists.findByUserIdAndStockCode(userId, code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "등록된 관심종목이 없습니다."));
        watchlists.delete(watchlist);
        return toBookmark(watchlist);
    }

    @Transactional(readOnly = true)
    public List<Bookmark> findAll(Long userId) {
        if (!users.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다.");
        }
        return watchlists.findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream().map(this::toBookmark).toList();
    }

    private void lockUser(Long userId) {
        users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 확인할 수 없습니다."));
    }

    private void validateCode(String code) {
        if (code == null || !code.matches("[0-9A-Z]{6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종목코드를 확인해주세요.");
        }
    }

    private Bookmark toBookmark(Watchlist watchlist) {
        return new Bookmark(watchlist.getStockCode(), watchlist.getId(), watchlist.getUserId());
    }

    public record Bookmark(String code, Long interest_id, Long user_id) {}
}
