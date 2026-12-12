package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.reporting.dto.common.StockStatusFilter;

public record InventoryStockCriteria(
    Long categoryId,
    String search,
    StockStatusFilter stockStatus,
    Boolean active,
    Integer page,
    Integer size,
    String sort
) {
}
