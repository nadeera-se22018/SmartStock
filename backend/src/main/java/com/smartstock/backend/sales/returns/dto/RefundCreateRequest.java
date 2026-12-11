package com.smartstock.backend.sales.returns.dto;

import com.smartstock.backend.sales.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundCreateRequest(
    @NotNull PaymentMethod paymentMethod,
    @NotNull @DecimalMin("0.0001") BigDecimal amount,
    @Size(max = 100) String referenceNumber
) {
}