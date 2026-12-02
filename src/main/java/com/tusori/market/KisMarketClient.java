package com.tusori.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.tusori.stock.KisClient;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

@Component
@RequiredArgsConstructor
public class KisMarketClient {

    private final KisClient client;

    public MarketData.Index index(String code) {
        JsonNode output = client.marketData("/uapi/domestic-stock/v1/quotations/inquire-index-price",
                "FHPUP02100000", Map.of("FID_COND_MRKT_DIV_CODE", "U", "FID_INPUT_ISCD", code));
        return parseIndex(output);
    }

    public List<MarketData.RankedStock> volumeRank(String code) {
        JsonNode output = client.marketData("/uapi/domestic-stock/v1/quotations/volume-rank",
                "FHPST01710000", Map.ofEntries(
                        Map.entry("FID_COND_MRKT_DIV_CODE", "J"),
                        Map.entry("FID_COND_SCR_DIV_CODE", "20171"),
                        Map.entry("FID_INPUT_ISCD", code),
                        Map.entry("FID_DIV_CLS_CODE", "0"),
                        Map.entry("FID_BLNG_CLS_CODE", "0"),
                        Map.entry("FID_TRGT_CLS_CODE", "111111111"),
                        Map.entry("FID_TRGT_EXLS_CLS_CODE", "000000"),
                        Map.entry("FID_INPUT_PRICE_1", ""),
                        Map.entry("FID_INPUT_PRICE_2", ""),
                        Map.entry("FID_VOL_CNT", ""),
                        Map.entry("FID_INPUT_DATE_1", "")));
        return parseRank(output);
    }

    MarketData.Index parseIndex(JsonNode output) {
        try {
            BigDecimal price = decimal(output, "bstp_nmix_prpr");
            if (price.signum() <= 0) {
                throw invalid();
            }
            String sign = output.path("prdy_vrss_sign").asText();
            return new MarketData.Index(price,
                    signed(decimal(output, "bstp_nmix_prdy_vrss"), sign),
                    signed(decimal(output, "bstp_nmix_prdy_ctrt"), sign));
        } catch (NumberFormatException e) {
            throw invalid();
        }
    }

    List<MarketData.RankedStock> parseRank(JsonNode output) {
        if (!output.isArray() || output.isEmpty()) {
            throw invalid();
        }
        List<MarketData.RankedStock> stocks = new ArrayList<>();
        try {
            for (JsonNode row : output) {
                String name = row.path("hts_kor_isnm").asText();
                long price = Long.parseLong(row.path("stck_prpr").asText());
                long volume = Long.parseLong(row.path("acml_vol").asText());
                if (name.isBlank() || price <= 0 || volume < 0) {
                    throw invalid();
                }
                String sign = row.path("prdy_vrss_sign").asText();
                stocks.add(new MarketData.RankedStock(name, Long.toString(price),
                        signed(decimal(row, "prdy_vrss"), sign).longValueExact(),
                        signed(decimal(row, "prdy_ctrt"), sign), volume));
            }
        } catch (NumberFormatException | ArithmeticException e) {
            throw invalid();
        }
        return stocks.stream().sorted(Comparator.comparingLong(MarketData.RankedStock::Volume).reversed())
                .limit(5).toList();
    }

    private BigDecimal decimal(JsonNode row, String field) {
        return new BigDecimal(row.path(field).asText());
    }

    private BigDecimal signed(BigDecimal value, String sign) {
        return switch (sign) {
            case "1", "2" -> value.abs();
            case "3" -> BigDecimal.ZERO;
            case "4", "5" -> value.abs().negate();
            default -> throw invalid();
        };
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "시장 시세 응답을 확인할 수 없습니다.");
    }
}
