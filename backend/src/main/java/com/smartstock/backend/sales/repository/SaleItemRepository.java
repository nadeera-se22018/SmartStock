package com.smartstock.backend.sales.repository;

import com.smartstock.backend.sales.entity.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {
}