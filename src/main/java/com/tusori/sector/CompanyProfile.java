package com.tusori.sector;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "company_profiles", indexes = @Index(name = "idx_company_industry", columnList = "industry"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyProfile {

    @Id
    @Column(length = 6)
    private String code;

    @Column(nullable = false)
    private String industry;

    private String listingDate;
    private String settleMonth;
    private String representative;
    @Column(length = 500)
    private String homePage;
    private String region;

    public CompanyProfile(String code, String industry, String listingDate, String settleMonth,
                          String representative, String homePage, String region) {
        this.code = code;
        this.industry = industry;
        this.listingDate = listingDate;
        this.settleMonth = settleMonth;
        this.representative = representative;
        this.homePage = homePage;
        this.region = region;
    }
}
