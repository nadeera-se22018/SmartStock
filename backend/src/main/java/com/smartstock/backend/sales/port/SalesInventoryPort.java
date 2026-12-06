package com.smartstock.backend.sales.port;

import java.util.List;

public interface SalesInventoryPort {
    void deductForSale(Long saleId, Long performedByUserId, List<SaleStockLine> lines);
}