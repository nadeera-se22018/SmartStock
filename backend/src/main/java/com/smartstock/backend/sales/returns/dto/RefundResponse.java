package com.smartstock.backend.sales.returns.dto;

import com.smartstock.backend.sales.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
    Long id,
    String refundNumber,
    Long salesReturnId,
    String returnNumber,
    PaymentMethod paymentMethod,
    BigDecimal amount,
    String referenceNumber,
    Long processedByUserId,
    String processedByUsername,
    Instant refundedAt
) {
}