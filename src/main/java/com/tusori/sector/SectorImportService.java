package com.tusori.sector;

import com.tusori.stock.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SectorImportService {

    private final StockRepository stocks;
    private final CompanyProfileRepository profiles;
    private final DailyPriceRepository prices;

    @Transactional
    public int saveProfiles(List<CompanyProfile> rows) {
        Set<String> codes = new HashSet<>();
        rows.forEach(row -> codes.add(row.getCode()));
        Set<String> known = new HashSet<>();
        stocks.findAllById(codes).forEach(stock -> known.add(stock.getCode()));
        List<CompanyProfile> matching = rows.stream().filter(row -> known.contains(row.getCode())).toList();
        profiles.saveAll(matching);
        return matching.size();
    }

    @Transactional
    public int savePrices(List<DailyPrice> rows) {
        List<String> codes = rows.stream().map(DailyPrice::getCode).toList();
        Set<String> known = new HashSet<>();
        stocks.findAllById(codes).forEach(stock -> known.add(stock.getCode()));
        Map<String, DailyPrice> previous = new HashMap<>();
        prices.findAllById(codes).forEach(price -> previous.put(price.getCode(), price));
        List<DailyPrice> matching = rows.stream().filter(row -> known.contains(row.getCode()))
                .filter(row -> !previous.containsKey(row.getCode())
                        || !row.getBaseDate().isBefore(previous.get(row.getCode()).getBaseDate())).toList();
        prices.saveAll(matching);
        return matching.size();
    }
}
