package com.yujeong.tusori.auth;

import com.yujeong.tusori.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/springboot/user")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/kakao")
    public ApiResponse<AuthService.LoginResponse> login(@RequestParam String code) {
        return ApiResponse.ok(authService.login(code));
    }
}
