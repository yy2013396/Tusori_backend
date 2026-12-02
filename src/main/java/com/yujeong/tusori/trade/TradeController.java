package com.yujeong.tusori.trade;

import com.yujeong.tusori.auth.AuthSupport;
import com.yujeong.tusori.common.ApiResponse;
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
            @RequestParam String code,
            @Valid @RequestBody OrderRequest request) {
        return ApiResponse.ok(tradeService.order(authSupport.getUserId(authorization),
                code, request.amount(), Trade.Side.BUY));
    }

    @PostMapping("/sell")
    public ApiResponse<TradeService.TradeResult> sell(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String code,
            @Valid @RequestBody OrderRequest request) {
        return ApiResponse.ok(tradeService.order(authSupport.getUserId(authorization),
                code, request.amount(), Trade.Side.SELL));
    }

    public record OrderRequest(Long price, @NotNull @Positive Long amount) {}
}
