package com.tusori.sector;

import com.fasterxml.jackson.databind.JsonNode;
import com.tusori.stock.KisClient;
import com.tusori.stock.Stock;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class CompanyQuoteClient {

    private static final String UNKNOWN = "미제공";
    private final KisClient kis;

    public SectorService.CompanyInfo current(Stock stock) {
        JsonNode output = kis.marketData("/uapi/domestic-stock/v1/quotations/inquire-price",
                "FHKST01010100", Map.of("FID_COND_MRKT_DIV_CODE", "J", "FID_INPUT_ISCD", stock.getCode()));
        return parse(stock, output);
    }

    SectorService.CompanyInfo parse(Stock stock, JsonNode row) {
        try {
            long price = number(row, "stck_prpr");
            long volume = number(row, "acml_vol");
            if (price <= 0 || volume < 0) {
                throw invalid();
            }
            String sign = row.path("prdy_vrss_sign").asText();
            long change = signed(decimal(row, "prdy_vrss"), sign).longValueExact();
            BigDecimal rate = signed(decimal(row, "prdy_ctrt"), sign);
            Object shares = metric(row, "lstn_stcn");
            Object cap = shares instanceof BigDecimal count ? count.multiply(BigDecimal.valueOf(price)) : UNKNOWN;
            return new SectorService.CompanyInfo(stock.getCode(), stock.getMarket(), stock.getName(),
                    Long.toString(price), change, rate, number(row, "stck_oprc"), number(row, "stck_hgpr"),
                    number(row, "stck_lwpr"), volume, cap, shares, metric(row, "per"), metric(row, "pbr"),
                    metric(row, "eps"), UNKNOWN, "KIS_REST", Instant.now().toString());
        } catch (NumberFormatException | ArithmeticException e) {
            throw invalid();
        }
    }

    public SectorService.CompanyInfo daily(Stock stock, DailyPrice price) {
        return new SectorService.CompanyInfo(stock.getCode(), stock.getMarket(), stock.getName(),
                Long.toString(price.getPrice()), price.getPriceChange(), price.getChangeRate(),
                price.getOpenPrice(), price.getHighPrice(), price.getLowPrice(), price.getVolume(),
                price.getMarketCap(), price.getListedShares(), UNKNOWN, UNKNOWN, UNKNOWN, UNKNOWN,
                "PUBLIC_DAILY", price.getBaseDate().toString());
    }

    private long number(JsonNode row, String field) {
        return decimal(row, field).longValueExact();
    }

    private BigDecimal decimal(JsonNode row, String field) {
        return new BigDecimal(row.path(field).asText());
    }

    private Object metric(JsonNode row, String field) {
        try {
            return decimal(row, field);
        } catch (NumberFormatException e) {
            return UNKNOWN;
        }
    }

    private BigDecimal signed(BigDecimal number, String sign) {
        return switch (sign) {
            case "1", "2" -> number.abs();
            case "3" -> BigDecimal.ZERO;
            case "4", "5" -> number.abs().negate();
            default -> throw invalid();
        };
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "종목 상세 시세 응답을 확인할 수 없습니다.");
    }
}
