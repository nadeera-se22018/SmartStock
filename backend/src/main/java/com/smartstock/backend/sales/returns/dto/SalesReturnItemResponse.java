package com.smartstock.backend.sales.returns.dto;

import com.smartstock.backend.sales.returns.entity.ReturnDisposition;

import java.math.BigDecimal;

public record SalesReturnItemResponse(
    Long saleItemId,
    Long productId,
    String productSku,
    String productName,
    BigDecimal soldQuantity,
    BigDecimal previouslyReturnedQuantity,
    BigDecimal quantity,
    ReturnDisposition disposition,
    BigDecimal returnValueAmount
) {
}