package com.tusori.stock;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Component
public class KisClient {

    private final RestClient client;
    private final String appKey;
    private final String appSecret;
    private String token;
    private Instant expiresAt = Instant.EPOCH;

    public KisClient(RestClient.Builder builder,
                     @Value("${kis.base-url}") String baseUrl,
                     @Value("${kis.app-key}") String appKey,
                     @Value("${kis.app-secret}") String appSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.client = builder.clone().requestFactory(factory).baseUrl(baseUrl).build();
        this.appKey = appKey;
        this.appSecret = appSecret;
    }

    private void checkConfiguration() {
        if (appKey.isBlank() || appSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "한국투자증권 API 설정이 필요합니다.");
        }
    }

    private synchronized String accessToken() {
        checkConfiguration();
        if (token != null && Instant.now().isBefore(expiresAt)) {
            return token;
        }
        JsonNode result = post("/oauth2/tokenP", Map.of(
                "grant_type", "client_credentials", "appkey", appKey, "appsecret", appSecret));
        String value = result.path("access_token").asText();
        long seconds = result.path("expires_in").asLong(0);
        if (value.isBlank() || seconds <= 60) {
            throw unavailable();
        }
        token = value;
        expiresAt = Instant.now().plusSeconds(seconds - 60);
        return token;
    }

    public String approvalKey() {
        checkConfiguration();
        JsonNode result = post("/oauth2/Approval", Map.of(
                "grant_type", "client_credentials", "appkey", appKey, "secretkey", appSecret));
        String key = result.path("approval_key").asText();
        if (key.isBlank()) {
            throw unavailable();
        }
        return key;
    }

    private JsonNode post(String path, Map<String, String> body) {
        try {
            JsonNode result = client.post().uri(path)
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(JsonNode.class);
            if (result == null) {
                throw unavailable();
            }
            return result;
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    public StockQuote getQuote(String code) {
        String accessToken = accessToken();
        try {
            JsonNode result = client.get()
                    .uri(builder -> builder.path("/uapi/domestic-stock/v1/quotations/inquire-price")
                            .queryParam("FID_COND_MRKT_DIV_CODE", "J")
                            .queryParam("FID_INPUT_ISCD", code).build())
                    .headers(headers -> {
                        headers.setBearerAuth(accessToken);
                        headers.set("appkey", appKey);
                        headers.set("appsecret", appSecret);
                        headers.set("tr_id", "FHKST01010100");
                        headers.set("custtype", "P");
                    }).retrieve().body(JsonNode.class);
            return parseQuote(code, result);
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    public JsonNode marketData(String path, String trId, Map<String, String> params) {
        String accessToken = accessToken();
        try {
            JsonNode result = client.get()
                    .uri(builder -> {
                        builder.path(path);
                        params.forEach((key, value) -> builder.queryParam(key, value));
                        return builder.build();
                    })
                    .headers(headers -> {
                        headers.setBearerAuth(accessToken);
                        headers.set("appkey", appKey);
                        headers.set("appsecret", appSecret);
                        headers.set("tr_id", trId);
                        headers.set("custtype", "P");
                    }).retrieve().body(JsonNode.class);
            if (result == null || !"0".equals(result.path("rt_cd").asText())) {
                throw unavailable();
            }
            return result.path("output");
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    StockQuote parseQuote(String code, JsonNode result) {
        if (result == null || !"0".equals(result.path("rt_cd").asText())) {
            throw unavailable();
        }
        JsonNode output = result.path("output");
        try {
            long price = number(output, "stck_prpr");
            if (price <= 0) {
                throw unavailable();
            }
            long change = number(output, "prdy_vrss");
            String sign = output.path("prdy_vrss_sign").asText();
            BigDecimal rate = new BigDecimal(output.path("prdy_ctrt").asText());
            if ("4".equals(sign) || "5".equals(sign)) {
                change = -Math.abs(change);
                rate = rate.abs().negate();
            }
            return new StockQuote(code, price, change, rate,
                    number(output, "stck_oprc"), number(output, "stck_hgpr"),
                    number(output, "stck_lwpr"), number(output, "acml_vol"),
                    Instant.now(), "KIS_REST");
        } catch (NumberFormatException e) {
            throw unavailable();
        }
    }

    private long number(JsonNode output, String field) {
        return Long.parseLong(output.path(field).asText());
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "한국투자증권 시세 API 요청에 실패했습니다.");
    }
}
