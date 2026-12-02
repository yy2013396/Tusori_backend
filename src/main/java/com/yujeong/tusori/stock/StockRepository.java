package com.yujeong.tusori.stock;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockRepository extends JpaRepository<Stock, String> {

    Page<Stock> findByNameContaining(String name, Pageable pageable);
}
