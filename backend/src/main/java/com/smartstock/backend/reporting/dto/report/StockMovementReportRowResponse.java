package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.Instant;

public record StockMovementReportRowResponse(
    Long movementId,
    Instant createdAt,
    Long productId,
    String sku,
    String productName,
    String movementType,
    BigDecimal quantity,
    BigDecimal quantityBefore,
    BigDecimal quantityAfter,
    String referenceType,
    Long referenceId,
    String reason,
    String performedByUsername
) {
}
