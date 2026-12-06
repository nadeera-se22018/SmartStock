package com.smartstock.backend.sales.dto;

import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.SaleStatus;

import java.time.Instant;

public record SaleSearchCriteria(
    Long customerId,
    Long cashierId,
    SaleStatus status,
    PaymentStatus paymentStatus,
    Instant from,
    Instant to,
    int page,
    int size,
    String sort
) {
}