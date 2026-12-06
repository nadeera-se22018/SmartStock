package com.smartstock.backend.sales.adapter;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.repository.SalesHistoryProjection;
import com.smartstock.backend.sales.repository.SalesHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesCustomerHistoryAdapterTest {
    @Mock private SalesHistoryRepository repository;

    @Test
    void mapsCustomerHistoryProjectionAndAppliesStablePagedSort() {
        SalesHistoryProjection projection = org.mockito.Mockito.mock(SalesHistoryProjection.class);
        when(projection.getSaleId()).thenReturn(31L);
        when(projection.getInvoiceNumber()).thenReturn("INV-000031");
        when(projection.getSaleDate()).thenReturn(Instant.parse("2026-12-01T10:00:00Z"));
        when(projection.getStatus()).thenReturn(SaleStatus.PARTIALLY_RETURNED);
        when(projection.getTotalAmount()).thenReturn(new BigDecimal("12.5000"));
        when(repository.findCustomerHistory(org.mockito.ArgumentMatchers.eq(8L), org.mockito.ArgumentMatchers.any()))
            .thenReturn(new PageImpl<>(List.of(projection)));

        var result = new SalesCustomerHistoryAdapter(repository).getSalesHistory(8L, 2, 10, "saleDate,asc");

        assertEquals(31L, result.content().getFirst().saleId());
        assertEquals("PARTIALLY_RETURNED", result.content().getFirst().status());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findCustomerHistory(org.mockito.ArgumentMatchers.eq(8L), pageable.capture());
        assertEquals(2, pageable.getValue().getPageNumber());
        assertEquals("saleDate", pageable.getValue().getSort().getOrderFor("saleDate").getProperty());
        assertEquals("id", pageable.getValue().getSort().getOrderFor("id").getProperty());
    }

    @Test
    void rejectsUnsupportedHistorySort() {
        assertThrows(InvalidRequestException.class, () ->
            new SalesCustomerHistoryAdapter(repository).getSalesHistory(8L, 0, 20, "status,desc"));
    }
}