package com.smartstock.backend.customer.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CustomerSaleSummaryResponse(
    Long saleId,
    String invoiceNumber,
    Instant saleDate,
    String status,
    BigDecimal totalAmount
) {
}