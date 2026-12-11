package com.smartstock.backend.sales.port;

import java.util.List;

public interface SalesReturnInventoryPort {
    void restoreForReturn(Long salesReturnId, Long performedByUserId, List<SaleReturnStockLine> lines);
}
