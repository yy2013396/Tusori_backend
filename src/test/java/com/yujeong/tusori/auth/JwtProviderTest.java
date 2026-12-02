package com.yujeong.tusori.auth;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtProviderTest {

    private static final String SECRET = "test-secret-for-jwt-provider-123456789";
    private final JwtProvider provider = new JwtProvider(SECRET, 60_000L);
    private final AuthSupport authSupport = new AuthSupport(provider);

    @Test
    void 발급한토큰으로회원번호를조회한다() {
        String token = provider.createToken(7L);

        assertThat(authSupport.getUserId("Bearer " + token)).isEqualTo(7L);
    }

    @Test
    void 다른키로발급한토큰은거부한다() {
        String token = new JwtProvider("another-test-secret-for-jwt-123456789", 60_000L)
                .createToken(7L);

        assertThatThrownBy(() -> provider.getUserId(token))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void 만료된토큰은거부한다() {
        Date now = new Date();
        String token = Jwts.builder()
                .subject("7")
                .issuedAt(new Date(now.getTime() - 120_000L))
                .expiration(new Date(now.getTime() - 60_000L))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> provider.getUserId(token))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(e.getReason()).contains("만료");
                });
    }

    @Test
    void 인증헤더가없으면거부한다() {
        assertThatThrownBy(() -> authSupport.getUserId(null))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
