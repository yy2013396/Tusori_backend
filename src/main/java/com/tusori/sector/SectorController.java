package com.tusori.sector;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/fastapi/sic")
@RequiredArgsConstructor
public class SectorController {

    private final SectorService service;

    @GetMapping
    public Map<String, List<String>> sectors() {
        return service.sectors();
    }

    @GetMapping("/{sector}")
    public List<SectorService.StockRow> list(@PathVariable String sector) {
        return service.list(sector);
    }

    @GetMapping("/{sector}/{name}")
    public SectorService.Detail detail(@PathVariable String sector, @PathVariable String name) {
        return service.detail(sector, name);
    }
}
