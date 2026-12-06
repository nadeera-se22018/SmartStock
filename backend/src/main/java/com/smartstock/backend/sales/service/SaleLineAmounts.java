package com.smartstock.backend.sales.service;

import java.math.BigDecimal;

public record SaleLineAmounts(
    BigDecimal subtotal,
    BigDecimal discountAmount,
    BigDecimal taxAmount,
    BigDecimal total
) {
}