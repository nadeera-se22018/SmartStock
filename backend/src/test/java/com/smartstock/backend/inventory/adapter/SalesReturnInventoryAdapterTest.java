package com.smartstock.backend.inventory.adapter;

import com.smartstock.backend.inventory.service.InventoryService;
import com.smartstock.backend.sales.port.SaleReturnStockLine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SalesReturnInventoryAdapterTest {
    @Mock private InventoryService inventoryService;

    @Test
    void delegatesRestorationToInventoryService() {
        List<SaleReturnStockLine> lines = List.of(new SaleReturnStockLine(7L, new BigDecimal("1.5000")));

        new SalesReturnInventoryAdapter(inventoryService).restoreForReturn(91L, 41L, lines);

        verify(inventoryService).restoreForReturn(91L, 41L, lines);
    }

    @Test
    void requiresAnExistingSaleReturnTransaction() throws NoSuchMethodException {
        Transactional transaction = SalesReturnInventoryAdapter.class
            .getMethod("restoreForReturn", Long.class, Long.class, List.class)
            .getAnnotation(Transactional.class);

        assertNotNull(transaction);
        assertEquals(Propagation.MANDATORY, transaction.propagation());
    }
}