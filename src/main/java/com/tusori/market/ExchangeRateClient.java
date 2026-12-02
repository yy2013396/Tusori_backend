package com.tusori.market;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.TreeMap;

@Component
public class ExchangeRateClient {

    private final RestClient client;

    public ExchangeRateClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        client = builder.clone().requestFactory(factory).baseUrl("https://api.frankfurter.dev").build();
    }

    public MarketData.ExchangeRate latest() {
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        try {
            JsonNode response = client.get().uri(builder -> builder.path("/v2/rates")
                    .queryParam("base", "USD").queryParam("quotes", "KRW")
                    .queryParam("from", today.minusDays(10)).queryParam("to", today)
                    .build()).retrieve().body(JsonNode.class);
            return parse(response);
        } catch (RestClientException e) {
            throw invalid();
        }
    }

    MarketData.ExchangeRate parse(JsonNode response) {
        if (response == null || !response.isArray()) {
            throw invalid();
        }
        TreeMap<LocalDate, BigDecimal> rates = new TreeMap<>();
        try {
            for (JsonNode row : response) {
                if (!"USD".equals(row.path("base").asText()) || !"KRW".equals(row.path("quote").asText())) {
                    throw invalid();
                }
                BigDecimal rate = new BigDecimal(row.path("rate").asText());
                if (rate.signum() <= 0) {
                    throw invalid();
                }
                rates.put(LocalDate.parse(row.path("date").asText()), rate);
            }
            if (rates.size() < 2) {
                throw invalid();
            }
            var latest = rates.lastEntry();
            BigDecimal previous = rates.lowerEntry(latest.getKey()).getValue();
            BigDecimal change = latest.getValue().subtract(previous);
            return new MarketData.ExchangeRate(latest.getValue(), change,
                    change.multiply(BigDecimal.valueOf(100)).divide(previous, 2, RoundingMode.HALF_UP),
                    latest.getKey());
        } catch (NumberFormatException | java.time.DateTimeException e) {
            throw invalid();
        }
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "환율 정보를 확인할 수 없습니다.");
    }
}
