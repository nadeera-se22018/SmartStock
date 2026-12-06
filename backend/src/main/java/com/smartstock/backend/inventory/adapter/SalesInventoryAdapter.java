package com.smartstock.backend.inventory.adapter;

import com.smartstock.backend.inventory.service.InventoryService;
import com.smartstock.backend.sales.port.SaleStockLine;
import com.smartstock.backend.sales.port.SalesInventoryPort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SalesInventoryAdapter implements SalesInventoryPort {
    private final InventoryService inventoryService;

    public SalesInventoryAdapter(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deductForSale(Long saleId, Long performedByUserId, List<SaleStockLine> lines) {
        inventoryService.deductForSale(saleId, performedByUserId, lines);
    }
}