package com.yujeong.tusori.stock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest
@Transactional
class StockCatalogServiceTest {

    @Autowired
    private StockRepository repository;

    @Test
    void 기존종목은중복저장하지않고최신기준일로갱신한다() {
        ListedStockClient client = mock(ListedStockClient.class);
        StockCatalogService service = new StockCatalogService(client, repository);
        LocalDate first = LocalDate.of(2026, 12, 1);
        LocalDate second = first.plusDays(1);
        when(client.getStocks(first, 1, 100)).thenReturn(
                List.of(new Stock("005930", "삼성전자", "KOSPI", null, first)));
        when(client.getStocks(second, 1, 100)).thenReturn(
                List.of(new Stock("005930", "삼성전자", "KOSPI", null, second)));

        assertThat(service.importPage(first, 1, 100)).isEqualTo(1);
        assertThat(service.importPage(second, 1, 100)).isEqualTo(1);
        assertThat(service.importPage(first, 1, 100)).isEqualTo(1);
        repository.flush();

        Stock found = repository.findById("005930").orElseThrow();
        assertThat(found.getBaseDate()).isEqualTo(second);
    }
}
