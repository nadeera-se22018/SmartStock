package com.smartstock.backend.kafka.event;

import java.math.BigDecimal;

public record InventoryLowStockEvent(
    Long productId,
    String sku,
    String productName,
    BigDecimal quantityOnHand,
    BigDecimal quantityReserved,
    BigDecimal availableQuantity,
    BigDecimal reorderLevel,
    boolean outOfStock,
    String triggerMovementType,
    String referenceType,
    Long referenceId
) {
}
