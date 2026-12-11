package com.smartstock.backend.inventory.adapter;

import com.smartstock.backend.inventory.service.InventoryService;
import com.smartstock.backend.sales.port.SaleReturnStockLine;
import com.smartstock.backend.sales.port.SalesReturnInventoryPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SalesReturnInventoryAdapter implements SalesReturnInventoryPort {
    private final InventoryService inventoryService;

    public SalesReturnInventoryAdapter(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void restoreForReturn(Long salesReturnId, Long performedByUserId, List<SaleReturnStockLine> lines) {
        inventoryService.restoreForReturn(salesReturnId, performedByUserId, lines);
    }
}
