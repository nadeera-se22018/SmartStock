package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;

public record InventoryStockSummaryResponse(
    BigDecimal totalValuation,
    BigDecimal totalRetailValue,
    long totalSkus
) {
}
