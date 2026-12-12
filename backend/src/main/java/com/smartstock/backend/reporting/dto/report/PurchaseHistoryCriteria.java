package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.purchasing.dto.PurchaseStatus;

import java.time.LocalDate;

public record PurchaseHistoryCriteria(
    LocalDate from,
    LocalDate to,
    Long supplierId,
    PurchaseStatus status,
    Integer page,
    Integer size,
    String sort
) {
}
