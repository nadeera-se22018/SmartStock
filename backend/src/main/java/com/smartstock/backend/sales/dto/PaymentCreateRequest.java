package com.smartstock.backend.sales.dto;

import com.smartstock.backend.sales.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentCreateRequest(
    @NotNull PaymentMethod paymentMethod,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
    @Size(max = 100) String referenceNumber
) {
}