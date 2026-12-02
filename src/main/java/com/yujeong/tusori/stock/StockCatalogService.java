package com.yujeong.tusori.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockCatalogService {

    private final ListedStockClient client;
    private final StockRepository repository;

    public int importPage(LocalDate date, int page, int size) {
        if (page < 1 || size < 1 || size > 200) {
            throw new IllegalArgumentException("페이지 번호와 조회 건수를 확인해주세요.");
        }
        List<Stock> stocks = client.getStocks(date, page, size);
        for (Stock stock : stocks) {
            Stock target = repository.findById(stock.getCode()).map(existing -> {
                existing.update(stock);
                return existing;
            }).orElse(stock);
            repository.save(target);
        }
        return stocks.size();
    }
}
