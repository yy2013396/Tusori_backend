package com.tusori.stock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;

import java.time.LocalDate;

@Component
@Order(0)
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "stock.import.enabled", havingValue = "true")
public class StockImportRunner implements ApplicationRunner {

    private final StockCatalogService service;

    @Value("${stock.import.date:}")
    private String date;
    @Value("${stock.import.page:1}")
    private int page;
    @Value("${stock.import.size:100}")
    private int size;

    @Override
    public void run(ApplicationArguments args) {
        int imported = service.importPage(LocalDate.parse(date), page, size);
        log.info("종목 정보 동기화: {}건", imported);
    }
}
