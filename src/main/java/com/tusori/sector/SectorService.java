package com.tusori.sector;

import com.tusori.stock.Stock;
import com.tusori.stock.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SectorService {

    private final CompanyProfileRepository profiles;
    private final DailyPriceRepository prices;
    private final StockRepository stocks;
    private final CompanyQuoteClient quotes;

    public Map<String, List<String>> sectors() {
        Map<String, Set<String>> groups = new LinkedHashMap<>();
        for (String market : List.of("KOSPI", "KOSDAQ", "KONEX")) {
            groups.put(market, new TreeSet<>());
        }
        List<CompanyProfile> rows = profiles.findAll();
        Map<String, Stock> catalog = catalog(rows);
        for (CompanyProfile row : rows) {
            Stock stock = catalog.get(row.getCode());
            if (stock != null && groups.containsKey(stock.getMarket())) {
                groups.get(stock.getMarket()).add(row.getIndustry());
            }
        }
        Map<String, List<String>> result = new LinkedHashMap<>();
        groups.forEach((market, industries) -> result.put(market, List.copyOf(industries)));
        return result;
    }

    public List<StockRow> list(String industry) {
        return entries(industry).stream().map(entry -> {
            DailyPrice price = entry.price();
            return new StockRow(entry.stock().getCode(), entry.stock().getName(),
                    Long.toString(price.getPrice()), price.getPriceChange(), price.getChangeRate(),
                    price.getVolume(), price.getBaseDate());
        }).toList();
    }

    public Detail detail(String industry, String name) {
        List<Entry> entries = entries(industry);
        List<Entry> matches = entries.stream().filter(entry -> entry.stock().getName().equals(name)
                || entry.stock().getCode().equals(name)).toList();
        if (matches.size() != 1) {
            throw new ResponseStatusException(matches.isEmpty() ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT,
                    "종목을 확인할 수 없습니다.");
        }
        Entry selected = matches.get(0);
        Map<String, CompanyInfo> loaded = new HashMap<>();
        CompanyInfo company = info(selected);
        loaded.put(company.Code(), company);
        List<CompanyInfo> peers = entries.stream()
                .filter(entry -> entry.stock().getMarket().equals(selected.stock().getMarket()))
                .filter(entry -> entry.price().getBaseDate().equals(selected.price().getBaseDate()))
                .sorted(Comparator.comparingLong((Entry entry) -> entry.price().getMarketCap()).reversed())
                .limit(5).map(entry -> loaded.computeIfAbsent(entry.stock().getCode(), key -> info(entry))).toList();

        CompanyProfile profile = selected.profile();
        CompanyContent content = new CompanyContent(profile.getIndustry(), profile.getListingDate(),
                profile.getSettleMonth(), profile.getRepresentative(), profile.getHomePage(), profile.getRegion());
        return new Detail(industry, company, List.of(content), peers);
    }

    private CompanyInfo info(Entry entry) {
        return "KONEX".equals(entry.stock().getMarket())
                ? quotes.daily(entry.stock(), entry.price()) : quotes.current(entry.stock());
    }

    private List<Entry> entries(String industry) {
        List<CompanyProfile> rows = profiles.findByIndustryOrderByCode(industry);
        Map<String, Stock> catalog = catalog(rows);
        Map<String, DailyPrice> daily = prices.findAllById(catalog.keySet()).stream()
                .collect(Collectors.toMap(DailyPrice::getCode, Function.identity()));
        return rows.stream().filter(row -> catalog.containsKey(row.getCode()) && daily.containsKey(row.getCode()))
                .map(row -> new Entry(row, catalog.get(row.getCode()), daily.get(row.getCode()))).toList();
    }

    private Map<String, Stock> catalog(List<CompanyProfile> rows) {
        return stocks.findAllById(rows.stream().map(CompanyProfile::getCode).toList()).stream()
                .collect(Collectors.toMap(Stock::getCode, Function.identity()));
    }

    private record Entry(CompanyProfile profile, Stock stock, DailyPrice price) {}
    public record StockRow(String Code, String Name, String Close, long Changes,
                           BigDecimal ChagesRatio, long Volume, LocalDate base_date) {}
    public record CompanyInfo(String Code, String Market, String Name, String Close, long Changes,
                              BigDecimal ChagesRatio, long Open, long High, long Low, long Volume,
                              Object Marcap, Object Stocks, Object PER, Object PBR, Object EPS, Object DIV,
                              String source, String as_of) {}
    public record CompanyContent(String Industry, String ListingDate, String SettleMonth,
                                 String Representative, String HomePage, String Region) {}
    public record Detail(String sector, CompanyInfo company_info, List<CompanyContent> company_content,
                         List<CompanyInfo> top_5_stocks_info) {}
}
