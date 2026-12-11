package com.smartstock.backend.sales.returns.dto;

import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SalesReturnItemRequest(
    @NotNull @Positive Long saleItemId,
    @NotNull @DecimalMin("0.0001") BigDecimal quantity,
    @NotNull ReturnDisposition disposition
) {
}