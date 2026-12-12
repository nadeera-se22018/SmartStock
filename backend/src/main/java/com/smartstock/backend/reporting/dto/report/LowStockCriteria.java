package com.smartstock.backend.reporting.dto.report;

public record LowStockCriteria(
    Long categoryId,
    String search,
    Boolean outOfStockOnly,
    Integer page,
    Integer size,
    String sort
) {
}
