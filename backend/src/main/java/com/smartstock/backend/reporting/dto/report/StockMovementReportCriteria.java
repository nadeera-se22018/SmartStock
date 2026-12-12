package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.inventory.entity.StockMovementType;

import java.time.LocalDate;

public record StockMovementReportCriteria(
    LocalDate from,
    LocalDate to,
    String timezone,
    Long productId,
    StockMovementType movementType,
    Long performedBy,
    Integer page,
    Integer size,
    String sort
) {
}
