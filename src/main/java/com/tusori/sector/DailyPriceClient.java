package com.tusori.sector;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Component
public class DailyPriceClient {

    private final RestClient client;
    private final String serviceKey;

    public DailyPriceClient(RestClient.Builder builder, @Value("${stock.api.service-key}") String serviceKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.client = builder.clone().baseUrl("https://apis.data.go.kr").requestFactory(factory).build();
        this.serviceKey = serviceKey;
    }

    public List<DailyPrice> fetch(LocalDate date, String market) {
        if (serviceKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "주식시세 API 설정이 필요합니다.");
        }
        Map<String, DailyPrice> all = new LinkedHashMap<>();
        int total = -1;
        for (int page = 1; page <= 20; page++) {
            Page result = parse(request(date, market, page), date, market);
            if (total == -1) {
                total = result.total();
            }
            if (total != result.total() || (result.prices().isEmpty() && all.size() < total)) {
                throw invalid();
            }
            for (DailyPrice price : result.prices()) {
                if (all.putIfAbsent(price.getCode(), price) != null) {
                    throw invalid();
                }
            }
            if (all.size() == total) {
                return List.copyOf(all.values());
            }
            if (all.size() > total) {
                throw invalid();
            }
        }
        throw invalid();
    }

    private JsonNode request(LocalDate date, String market, int page) {
        try {
            return client.get().uri(builder -> builder.path("/1160100/GetStockSecuritiesInfoService_V2/getStockPriceInfo_V2")
                    .queryParam("serviceKey", "{key}").queryParam("resultType", "json")
                    .queryParam("basDt", date.format(DateTimeFormatter.BASIC_ISO_DATE))
                    .queryParam("mrktCls", market).queryParam("pageNo", page)
                    .queryParam("numOfRows", 1000).build(serviceKey)).retrieve().body(JsonNode.class);
        } catch (RestClientException e) {
            throw invalid();
        }
    }

    Page parse(JsonNode result, LocalDate date, String market) {
        if (result == null || !"00".equals(result.path("response").path("header").path("resultCode").asText())) {
            throw invalid();
        }
        JsonNode body = result.path("response").path("body");
        int total = body.path("totalCount").asInt(-1);
        JsonNode items = body.path("items").path("item");
        List<JsonNode> rows = new ArrayList<>();
        if (items.isArray()) {
            items.forEach(rows::add);
        } else if (items.isObject()) {
            rows.add(items);
        }
        if (total < 0 || rows.size() > total || (total > 0 && rows.isEmpty())) {
            throw invalid();
        }
        List<DailyPrice> prices = new ArrayList<>();
        try {
            for (JsonNode row : rows) {
                String code = row.path("srtnCd").asText().replaceFirst("^A(?=[0-9]{6}$)", "");
                if (!code.matches("[0-9]{6}") || !market.equals(row.path("mrktCls").asText())
                        || !date.format(DateTimeFormatter.BASIC_ISO_DATE).equals(row.path("basDt").asText())) {
                    throw invalid();
                }
                long price = number(row, "clpr");
                long volume = number(row, "trqu");
                long shares = number(row, "lstgStCnt");
                long cap = number(row, "mrktTotAmt");
                if (price <= 0 || volume < 0 || shares < 0 || cap < 0) {
                    throw invalid();
                }
                prices.add(new DailyPrice(code, date, price, number(row, "vs"),
                        new BigDecimal(row.path("fltRt").asText()), number(row, "mkp"),
                        number(row, "hipr"), number(row, "lopr"), volume, shares, cap));
            }
        } catch (NumberFormatException e) {
            throw invalid();
        }
        return new Page(total, prices);
    }

    private long number(JsonNode row, String field) {
        return Long.parseLong(row.path(field).asText());
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "일별 주식시세 응답을 확인할 수 없습니다.");
    }

    record Page(int total, List<DailyPrice> prices) {}
}
