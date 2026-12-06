package com.smartstock.backend.sales.dto;

import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.SaleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SaleResponse(
    Long id,
    String invoiceNumber,
    SaleStatus status,
    PaymentStatus paymentStatus,
    Instant saleDate,
    Long customerId,
    String customerName,
    Long cashierId,
    String cashierName,
    String currencyCode,
    BigDecimal subtotal,
    BigDecimal discountAmount,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    BigDecimal amountDue,
    String notes,
    List<SaleItemResponse> items,
    List<PaymentResponse> payments,
    Instant createdAt,
    Instant updatedAt
) {
}