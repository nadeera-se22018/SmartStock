package com.smartstock.backend.sales.port;

import java.math.BigDecimal;

public record SaleStockLine(Long productId, BigDecimal quantity) {
}