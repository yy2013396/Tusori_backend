package com.tusori.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.URI;
import java.util.Arrays;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] origins;

    public WebConfig(@Value("${app.cors.allowed-origins}") String allowedOrigins) {
        origins = Arrays.stream(allowedOrigins.split(",")).map(String::strip)
                .filter(origin -> !origin.isEmpty()).distinct().toArray(String[]::new);
        for (String origin : origins) {
            URI uri = URI.create(origin);
            if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                    || uri.getHost() == null || uri.getRawUserInfo() != null
                    || !uri.getRawPath().isEmpty() || uri.getRawQuery() != null
                    || uri.getRawFragment() != null) {
                throw new IllegalArgumentException("CORS 허용 주소를 확인해주세요.");
            }
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        for (String path : new String[]{"/springboot/**", "/fastapi/**"}) {
            registry.addMapping(path).allowedOrigins(origins)
                    .allowedMethods("GET", "POST", "DELETE", "PATCH", "OPTIONS")
                    .allowedHeaders("Authorization", "Content-Type", "Idempotency-Key")
                    .allowCredentials(false).maxAge(3600);
        }
    }
}
