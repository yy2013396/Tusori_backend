package com.tusori.market;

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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Component
public class KonexMarketClient {

    private final RestClient client;
    private final String serviceKey;
    private MarketData.DailyRank cached;
    private Instant expiresAt = Instant.EPOCH;

    public KonexMarketClient(RestClient.Builder builder, @Value("${stock.api.service-key}") String serviceKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.client = builder.clone().requestFactory(factory).baseUrl("https://apis.data.go.kr").build();
        this.serviceKey = serviceKey;
    }

    public synchronized MarketData.DailyRank latest() {
        if (cached != null && Instant.now().isBefore(expiresAt)) {
            return cached;
        }
        if (serviceKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "주식시세 API 설정이 필요합니다.");
        }
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        for (int i = 1; i <= 10; i++) {
            LocalDate date = today.minusDays(i);
            if (date.getDayOfWeek().getValue() > 5) {
                continue;
            }
            var result = parse(fetch(date), date);
            if (!result.stocks().isEmpty()) {
                cached = result;
                expiresAt = Instant.now().plusSeconds(1800);
                return result;
            }
        }
        throw invalid();
    }

    private JsonNode fetch(LocalDate date) {
        try {
            return client.get().uri(builder -> builder.path("/1160100/GetStockSecuritiesInfoService_V2/getStockPriceInfo_V2")
                    .queryParam("serviceKey", "{key}").queryParam("resultType", "json")
                    .queryParam("basDt", date.format(DateTimeFormatter.BASIC_ISO_DATE))
                    .queryParam("mrktCls", "KONEX").queryParam("pageNo", 1)
                    .queryParam("numOfRows", 1000).build(serviceKey)).retrieve().body(JsonNode.class);
        } catch (RestClientException e) {
            throw invalid();
        }
    }

    MarketData.DailyRank parse(JsonNode result, LocalDate date) {
        if (result == null || !"00".equals(result.path("response").path("header").path("resultCode").asText())) {
            throw invalid();
        }
        JsonNode body = result.path("response").path("body");
        int total = body.path("totalCount").asInt(-1);
        JsonNode items = body.path("items").path("item");
        if (total == 0) {
            return new MarketData.DailyRank(date, List.of());
        }
        List<JsonNode> rows = new ArrayList<>();
        if (items.isArray()) {
            items.forEach(rows::add);
        } else if (items.isObject()) {
            rows.add(items);
        }
        if (total < 0 || total != rows.size()) {
            throw invalid();
        }

        List<MarketData.RankedStock> stocks = new ArrayList<>();
        try {
            for (JsonNode row : rows) {
                String name = row.path("itmsNm").asText();
                String price = row.path("clpr").asText();
                long volume = Long.parseLong(row.path("trqu").asText());
                if (!"KONEX".equals(row.path("mrktCls").asText())
                        || !date.format(DateTimeFormatter.BASIC_ISO_DATE).equals(row.path("basDt").asText())
                        || name.isBlank() || Long.parseLong(price) <= 0 || volume < 0) {
                    throw invalid();
                }
                stocks.add(new MarketData.RankedStock(name, price, Long.parseLong(row.path("vs").asText()),
                        new BigDecimal(row.path("fltRt").asText()), volume));
            }
        } catch (NumberFormatException e) {
            throw invalid();
        }
        return new MarketData.DailyRank(date, stocks.stream()
                .sorted(Comparator.comparingLong(MarketData.RankedStock::Volume).reversed())
                .limit(5).toList());
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "코넥스 일별 시세를 확인할 수 없습니다.");
    }
}
