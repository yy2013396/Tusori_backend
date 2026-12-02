package com.yujeong.tusori.mypage;

import com.yujeong.tusori.auth.AuthSupport;
import com.yujeong.tusori.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PortfolioController {

    private final AuthSupport auth;
    private final PortfolioService service;
    private final PortfolioSnapshot snapshots;

    @GetMapping("/fastapi/mypage")
    public PortfolioService.MyPage mypage(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.mypage(auth.getUserId(authorization));
    }

    @GetMapping("/fastapi/home/user")
    public PortfolioService.HomeUser home(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.home(auth.getUserId(authorization));
    }

    @DeleteMapping("/springboot/user")
    public ApiResponse<Void> reset(@RequestHeader(value = "Authorization", required = false) String authorization) {
        snapshots.reset(auth.getUserId(authorization));
        return ApiResponse.ok(null);
    }
}
