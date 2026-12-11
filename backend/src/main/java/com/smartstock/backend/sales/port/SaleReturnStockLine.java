package com.smartstock.backend.sales.port;

import java.math.BigDecimal;

public record SaleReturnStockLine(Long productId, BigDecimal quantity) {
}
