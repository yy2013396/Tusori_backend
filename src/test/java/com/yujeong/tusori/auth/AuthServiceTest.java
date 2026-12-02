package com.yujeong.tusori.auth;

import com.yujeong.tusori.user.User;
import com.yujeong.tusori.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private final KakaoClient kakaoClient = mock(KakaoClient.class);
    private final UserRepository repository = mock(UserRepository.class);
    private final JwtProvider jwtProvider = new JwtProvider("test-secret-for-auth-service-123456789", 60_000L);
    private final AuthService service = new AuthService(kakaoClient, repository, jwtProvider);

    @Test
    void 처음로그인한회원에게초기자산과토큰을발급한다() {
        when(kakaoClient.login("code")).thenReturn(
                new KakaoClient.KakaoUser(123L, null, new KakaoClient.Properties("투설이")));
        when(repository.findByKakaoId(123L)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            assertThat(user.getKakaoId()).isEqualTo(123L);
            assertThat(user.getAssets()).isEqualTo(10_000_000L);
            ReflectionTestUtils.setField(user, "id", 1L);
            return user;
        });

        AuthService.LoginResponse response = service.login("code");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.nickname()).isEqualTo("투설이");
        assertThat(jwtProvider.getUserId(response.accessToken())).isEqualTo(1L);
    }

    @Test
    void 기존회원은다시생성하지않는다() {
        User user = new User(123L, null, "기존 회원");
        ReflectionTestUtils.setField(user, "id", 2L);
        when(kakaoClient.login("code")).thenReturn(new KakaoClient.KakaoUser(123L, null, null));
        when(repository.findByKakaoId(123L)).thenReturn(Optional.of(user));

        AuthService.LoginResponse response = service.login("code");

        assertThat(response.id()).isEqualTo(2L);
        verify(repository, never()).saveAndFlush(any(User.class));
    }
}
