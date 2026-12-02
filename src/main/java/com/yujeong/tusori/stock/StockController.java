package com.yujeong.tusori.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/springboot/stocks")
public class StockController {

    private final StockRepository repository;
    private final StockQuoteService quoteService;

    @GetMapping
    public Page<Stock> search(@RequestParam(defaultValue = "") String name,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "50") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지 범위를 확인해주세요.");
        }
        return repository.findByNameContaining(name, PageRequest.of(page, size, Sort.by("name", "code")));
    }

    @GetMapping("/{code}/quote")
    public StockQuote quote(@PathVariable String code) {
        if (!code.matches("[0-9A-Z]{6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "종목코드를 확인해주세요.");
        }
        return quoteService.getQuote(code);
    }
}
