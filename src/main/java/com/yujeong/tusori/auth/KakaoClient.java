package com.yujeong.tusori.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class KakaoClient {

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;

    public KakaoClient(RestClient.Builder builder,
                       @Value("${kakao.client-id}") String clientId,
                       @Value("${kakao.client-secret}") String clientSecret,
                       @Value("${kakao.redirect-uri}") String redirectUri) {
        this.restClient = builder.build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
    }

    public KakaoUser login(String code) {
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "인가 코드가 필요합니다.");
        }
        if (clientId.isBlank()) {
            throw new IllegalStateException("카카오 로그인 설정이 필요합니다.");
        }

        String accessToken = requestToken(code);
        try {
            KakaoUser user = restClient.get()
                    .uri("https://kapi.kakao.com/v2/user/me")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(KakaoUser.class);
            if (user == null || user.id() == null || user.id() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 회원 정보를 확인할 수 없습니다.");
            }
            return user;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 회원 정보 조회에 실패했습니다.");
        }
    }

    private String requestToken(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", clientId);
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (!clientSecret.isBlank()) {
            form.add("client_secret", clientSecret);
        }

        try {
            KakaoToken token = restClient.post()
                    .uri("https://kauth.kakao.com/oauth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(KakaoToken.class);
            if (token == null || token.access_token() == null || token.access_token().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 토큰을 받지 못했습니다.");
            }
            return token.access_token();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 400 || e.getStatusCode().value() == 401) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "카카오 인증에 실패했습니다.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 토큰 요청에 실패했습니다.");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 서버 연결에 실패했습니다.");
        }
    }

    record KakaoToken(String access_token) {}
    public record KakaoUser(Long id, KakaoAccount kakao_account, Properties properties) {}
    public record KakaoAccount(String email, Profile profile) {}
    public record Profile(String nickname) {}
    public record Properties(String nickname) {}
}
