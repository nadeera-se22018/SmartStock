package com.smartstock.backend.reporting.dto.dashboard;

import java.math.BigDecimal;

public record ReorderRecommendationResponse(
    Long productId,
    String sku,
    String productName,
    String categoryName,
    BigDecimal quantityOnHand,
    BigDecimal reorderLevel,
    BigDecimal averageDailyUnitsSold,
    Integer estimatedDaysUntilStockout,
    BigDecimal recommendedReorderQuantity,
    BigDecimal estimatedReorderCost,
    String urgency,
    String reason
) {
}
