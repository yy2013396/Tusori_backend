package com.yujeong.tusori.stock;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Component
public class ListedStockClient {

    private final RestClient client;
    private final String serviceKey;

    public ListedStockClient(RestClient.Builder builder, @Value("${stock.api.service-key}") String serviceKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.client = builder.clone().requestFactory(factory).baseUrl("https://apis.data.go.kr").build();
        this.serviceKey = serviceKey;
    }

    public List<Stock> getStocks(LocalDate date, int page, int size) {
        if (serviceKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "공공데이터 API 설정이 필요합니다.");
        }
        try {
            JsonNode result = client.get()
                    .uri(builder -> builder.path("/1160100/GetKrxListedInfoService_V2/getItemInfo_V2")
                            .queryParam("serviceKey", "{key}")
                            .queryParam("resultType", "json")
                            .queryParam("basDt", date.format(DateTimeFormatter.BASIC_ISO_DATE))
                            .queryParam("pageNo", page)
                            .queryParam("numOfRows", size)
                            .build(serviceKey))
                    .retrieve().body(JsonNode.class);
            return parse(result, date);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "상장종목 조회에 실패했습니다.");
        }
    }

    List<Stock> parse(JsonNode result, LocalDate date) {
        if (result == null || !"00".equals(result.path("response").path("header").path("resultCode").asText())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "상장종목 API 응답 오류");
        }
        JsonNode items = result.path("response").path("body").path("items").path("item");
        List<Stock> stocks = new ArrayList<>();
        if (items.isObject()) {
            stocks.add(toStock(items, date));
        } else if (items.isArray()) {
            for (JsonNode item : items) {
                stocks.add(toStock(item, date));
            }
        }
        return stocks;
    }

    private Stock toStock(JsonNode item, LocalDate date) {
        String code = item.path("srtnCd").asText();
        if (code.matches("A[0-9A-Z]{6}")) {
            code = code.substring(1);
        }
        String name = item.path("itmsNm").asText();
        String market = item.path("mrktCtg").asText();
        if (!code.matches("[0-9A-Z]{6}") || name.isBlank() || market.isBlank()
                || !date.format(DateTimeFormatter.BASIC_ISO_DATE).equals(item.path("basDt").asText())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "상장종목 응답 형식 오류");
        }
        String corporateNumber = item.path("crno").asText();
        return new Stock(code, name, market, corporateNumber.isBlank() ? null : corporateNumber, date);
    }
}
