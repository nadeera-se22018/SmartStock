package com.smartstock.backend.sales.repository;

import com.smartstock.backend.sales.entity.SaleStatus;

import java.math.BigDecimal;
import java.time.Instant;

public interface SalesHistoryProjection {
    Long getSaleId();
    String getInvoiceNumber();
    Instant getSaleDate();
    SaleStatus getStatus();
    BigDecimal getTotalAmount();
}