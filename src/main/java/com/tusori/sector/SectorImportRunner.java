package com.tusori.sector;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

@Component
@Order(100)
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "sector.import.enabled", havingValue = "true")
public class SectorImportRunner implements ApplicationRunner {

    private final SectorImportService service;
    private final DailyPriceClient client;

    @Value("${sector.import.profile-file:}")
    private String profileFile;

    @Value("${sector.import.date:}")
    private String date;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!profileFile.isBlank()) {
            int count = service.saveProfiles(parseProfiles(Files.readAllLines(Path.of(profileFile))));
            log.info("기업 개요 등록: {}건", count);
        }
        if (!date.isBlank()) {
            for (String market : List.of("KOSPI", "KOSDAQ", "KONEX")) {
                var rows = client.fetch(LocalDate.parse(date), market);
                if (rows.isEmpty()) {
                    throw new IllegalStateException("일별 시세가 없는 시장: " + market);
                }
                log.info("{} 일별 시세 등록: {}건", market, service.savePrices(rows));
            }
        }
    }

    static List<CompanyProfile> parseProfiles(List<String> lines) {
        if (lines.isEmpty() || !lines.get(0).replace("\uFEFF", "").equals(
                "code\tindustry\tlistingDate\tsettleMonth\trepresentative\thomePage\tregion")) {
            throw new IllegalArgumentException("기업 개요 TSV 헤더를 확인해주세요.");
        }
        List<CompanyProfile> result = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            String[] fields = lines.get(i).split("\t", -1);
            if (fields.length != 7 || !fields[0].matches("[0-9]{6}") || fields[1].isBlank()
                    || !codes.add(fields[0])) {
                throw new IllegalArgumentException("기업 개요 TSV " + (i + 1) + "행을 확인해주세요.");
            }
            String url = fields[5].strip();
            if (!url.isEmpty() && !url.startsWith("https://") && !url.startsWith("http://")) {
                throw new IllegalArgumentException("기업 홈페이지 주소를 확인해주세요.");
            }
            result.add(new CompanyProfile(fields[0], fields[1].strip(), fields[2].strip(),
                    fields[3].strip(), fields[4].strip(), url, fields[6].strip()));
        }
        return result;
    }
}
