package com.smartstock.backend.sales.returns.dto;

import com.smartstock.backend.sales.returns.entity.SalesReturnStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SalesReturnResponse(
    Long id,
    String returnNumber,
    Long saleId,
    String invoiceNumber,
    SalesReturnStatus status,
    String reason,
    Long processedByUserId,
    String processedByUsername,
    BigDecimal returnValueAmount,
    BigDecimal refundedAmount,
    Instant returnedAt,
    List<SalesReturnItemResponse> items
) {
}