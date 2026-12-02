package com.yujeong.tusori.auth;

import com.yujeong.tusori.user.User;
import com.yujeong.tusori.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoClient kakaoClient;
    private final UserRepository userRepository;
    private final JwtProvider jwtProvider;

    public LoginResponse login(String code) {
        KakaoClient.KakaoUser kakaoUser = kakaoClient.login(code);
        User user = userRepository.findByKakaoId(kakaoUser.id())
                .orElseGet(() -> register(kakaoUser));
        return new LoginResponse(user.getId(), user.getNickname(), jwtProvider.createToken(user.getId()));
    }

    private User register(KakaoClient.KakaoUser kakaoUser) {
        String email = kakaoUser.kakao_account() == null ? null : kakaoUser.kakao_account().email();
        String nickname = "투설이";
        if (kakaoUser.kakao_account() != null && kakaoUser.kakao_account().profile() != null) {
            nickname = kakaoUser.kakao_account().profile().nickname();
        }
        if ((nickname == null || nickname.isBlank() || "투설이".equals(nickname))
                && kakaoUser.properties() != null && kakaoUser.properties().nickname() != null
                && !kakaoUser.properties().nickname().isBlank()) {
            nickname = kakaoUser.properties().nickname();
        }
        if (nickname == null || nickname.isBlank()) {
            nickname = "투설이";
        }
        try {
            return userRepository.saveAndFlush(new User(kakaoUser.id(), email, nickname));
        } catch (DataIntegrityViolationException e) {
            return userRepository.findByKakaoId(kakaoUser.id()).orElseThrow(() -> e);
        }
    }

    public record LoginResponse(Long id, String nickname, String accessToken) {}
}
