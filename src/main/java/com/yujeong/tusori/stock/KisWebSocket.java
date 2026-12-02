package com.yujeong.tusori.stock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

@Component
@EnableScheduling
@Slf4j
@ConditionalOnProperty(name = "kis.websocket.enabled", havingValue = "true")
public class KisWebSocket {

    private final KisClient client;
    private final StockQuoteService quoteService;
    private final ObjectMapper mapper;
    private final URI uri;
    private final List<String> codes;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private volatile WebSocket socket;
    private volatile Instant lastMessage = Instant.EPOCH;

    public KisWebSocket(KisClient client, StockQuoteService quoteService, ObjectMapper mapper,
                        @Value("${kis.websocket.url}") String url,
                        @Value("${kis.websocket.codes}") String codes) {
        this.client = client;
        this.quoteService = quoteService;
        this.mapper = mapper;
        this.uri = URI.create(url);
        this.codes = Arrays.stream(codes.split(",")).map(String::trim)
                .filter(code -> !code.isEmpty()).distinct().toList();
        if (this.codes.isEmpty() || this.codes.size() > 20
                || this.codes.stream().anyMatch(code -> !code.matches("[0-9A-Z]{6}"))) {
            throw new IllegalArgumentException("WebSocket 구독 종목은 1~20개로 설정해주세요.");
        }
    }

    @Scheduled(fixedDelay = 30000)
    public void connect() {
        if (socket != null && !socket.isInputClosed() && !socket.isOutputClosed()
                && lastMessage.isAfter(Instant.now().minusSeconds(90))) {
            return;
        }
        disconnect();
        try {
            String approvalKey = client.approvalKey();
            lastMessage = Instant.now();
            socket = httpClient.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(uri, new Listener()).get(15, TimeUnit.SECONDS);
            for (String code : codes) {
                String request = mapper.writeValueAsString(Map.of(
                        "header", Map.of("approval_key", approvalKey, "custtype", "P",
                                "tr_type", "1", "content-type", "utf-8"),
                        "body", Map.of("input", Map.of("tr_id", "H0STCNT0", "tr_key", code))));
                socket.sendText(request, true).get(10, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            disconnect();
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            disconnect();
            log.warn("한국투자증권 실시간 시세 연결에 실패했습니다.");
        }
    }

    @PreDestroy
    public void disconnect() {
        WebSocket current = socket;
        socket = null;
        if (current != null) {
            current.abort();
        }
    }

    private class Listener implements WebSocket.Listener {

        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            lastMessage = Instant.now();
            if (buffer.length() + data.length() > 500_000) {
                webSocket.abort();
                return null;
            }
            buffer.append(data);
            CompletionStage<?> result = null;
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                if (message.startsWith("{")) {
                    try {
                        JsonNode json = mapper.readTree(message);
                        if ("PINGPONG".equals(json.path("header").path("tr_id").asText())) {
                            byte[] payload = message.getBytes(StandardCharsets.UTF_8);
                            if (payload.length <= 125) {
                                result = webSocket.sendPong(ByteBuffer.wrap(payload));
                            } else {
                                webSocket.abort();
                            }
                        } else if ("1".equals(json.path("body").path("rt_cd").asText())) {
                            log.warn("실시간 시세 구독 요청이 거부되었습니다.");
                        }
                    } catch (Exception e) {
                        log.warn("실시간 시세 제어 메시지를 처리하지 못했습니다.");
                    }
                } else {
                    KisTradeMessage.parse(message, Instant.now()).stream()
                            .filter(quote -> codes.contains(quote.code()))
                            .forEach(quoteService::update);
                }
            }
            webSocket.request(1);
            return result;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            webSocket.abort();
            log.warn("실시간 시세 연결이 끊겼습니다.");
        }
    }
}
