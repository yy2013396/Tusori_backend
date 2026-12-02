package com.tusori.sector;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompanyProfileRepository extends JpaRepository<CompanyProfile, String> {

    List<CompanyProfile> findByIndustryOrderByCode(String industry);
}
