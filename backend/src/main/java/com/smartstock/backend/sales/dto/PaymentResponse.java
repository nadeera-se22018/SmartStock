package com.smartstock.backend.sales.dto;

import com.smartstock.backend.sales.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
    Long id,
    Long saleId,
    PaymentMethod paymentMethod,
    BigDecimal amount,
    Instant paidAt,
    String referenceNumber,
    Long recordedByUserId,
    String recordedByUsername
) {
}