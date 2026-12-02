package com.yujeong.tusori.watchlist;

import com.yujeong.tusori.auth.AuthSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class WatchlistController {

    private final WatchlistService service;
    private final AuthSupport authSupport;

    @PostMapping("/fastapi/sic/{sector}/{code}")
    public WatchlistService.Bookmark add(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String sector, @PathVariable String code) {
        return service.add(authSupport.getUserId(authorization), code);
    }

    @DeleteMapping("/fastapi/sic/{sector}/{code}")
    public WatchlistService.Bookmark remove(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String sector, @PathVariable String code) {
        return service.remove(authSupport.getUserId(authorization), code);
    }

    @GetMapping("/springboot/watchlist")
    public List<WatchlistService.Bookmark> findAll(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return service.findAll(authSupport.getUserId(authorization));
    }
}
