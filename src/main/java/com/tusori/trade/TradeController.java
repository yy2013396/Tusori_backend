package com.tusori.trade;

import com.tusori.auth.AuthSupport;
import com.tusori.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/springboot/sic")
public class TradeController {

    private final AuthSupport authSupport;
    private final TradeService tradeService;

    @PostMapping("/buy")
    public ApiResponse<TradeService.TradeResult> buy(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
            @RequestParam String code,
            @Valid @RequestBody OrderRequest request) {
        return order(authorization, requestKey, code, request, Trade.Side.BUY);
    }

    @PostMapping("/sell")
    public ApiResponse<TradeService.TradeResult> sell(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
            @RequestParam String code,
            @Valid @RequestBody OrderRequest request) {
        return order(authorization, requestKey, code, request, Trade.Side.SELL);
    }

    private ApiResponse<TradeService.TradeResult> order(String authorization, String requestKey,
                                                        String code, OrderRequest request, Trade.Side side) {
        Long userId = authSupport.getUserId(authorization);
        return ApiResponse.ok(requestKey == null
                ? tradeService.order(userId, code, request.amount(), side)
                : tradeService.order(userId, code, request.amount(), side, requestKey));
    }

    public record OrderRequest(Long price, @NotNull @Positive Long amount) {}
}
