package com.yujeong.tusori.stock;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class KisTradeMessageTest {

    @Test
    void 여러체결건의현재가와누적거래량을읽는다() {
        Instant receivedAt = Instant.parse("2026-12-02T01:00:00Z");
        String message = "0|H0STCNT0|002|" + tick("005930", "70000") + "^" + tick("000660", "200000");

        assertThat(KisTradeMessage.parse(message, receivedAt))
                .hasSize(2)
                .satisfiesExactly(first -> {
                    assertThat(first.code()).isEqualTo("005930");
                    assertThat(first.price()).isEqualTo(70000L);
                    assertThat(first.change()).isEqualTo(-500L);
                    assertThat(first.volume()).isEqualTo(1000000L);
                    assertThat(first.receivedAt()).isEqualTo(receivedAt);
                }, second -> {
                    assertThat(second.code()).isEqualTo("000660");
                    assertThat(second.price()).isEqualTo(200000L);
                });
    }

    @Test
    void 불완전한메시지는무시한다() {
        assertThat(KisTradeMessage.parse("0|H0STCNT0|002|005930^100000^70000", Instant.now())).isEmpty();
        assertThat(KisTradeMessage.parse("0|H0STASP0|001|005930", Instant.now())).isEmpty();
    }

    private String tick(String code, String price) {
        String[] fields = new String[46];
        Arrays.fill(fields, "0");
        fields[0] = code;
        fields[1] = "100000";
        fields[2] = price;
        fields[3] = "5";
        fields[4] = "500";
        fields[5] = "0.71";
        fields[7] = "71000";
        fields[8] = "71500";
        fields[9] = "69500";
        fields[13] = "1000000";
        return String.join("^", fields);
    }
}
