package com.smartstock.backend.sales.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SaleItemRequest(
    @NotNull @Positive Long productId,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal quantity,
    @DecimalMin("0.0000") @DecimalMax("100.0000") BigDecimal discountRate
) {
}