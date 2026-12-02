package com.tusori.market;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MarketController {

    private final MarketService market;

    @GetMapping("/fastapi/home")
    public MarketData home() {
        return market.home();
    }
}
