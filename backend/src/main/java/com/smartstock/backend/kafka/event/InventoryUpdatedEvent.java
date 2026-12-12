package com.smartstock.backend.kafka.event;

import java.math.BigDecimal;

public record InventoryUpdatedEvent(
    Long movementId,
    Long productId,
    String sku,
    String productName,
    String movementType,
    BigDecimal quantity,
    BigDecimal quantityBefore,
    BigDecimal quantityAfter,
    BigDecimal reorderLevel,
    String referenceType,
    Long referenceId,
    Long performedByUserId
) {
}
