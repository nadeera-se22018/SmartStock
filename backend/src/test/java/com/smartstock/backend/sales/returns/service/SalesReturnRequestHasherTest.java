package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemRequest;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SalesReturnRequestHasherTest {
    private final SalesReturnRequestHasher hasher = new SalesReturnRequestHasher();

    @Test
    void returnHashDoesNotDependOnRequestLineOrder() {
        SalesReturnCreateRequest first = new SalesReturnCreateRequest(" reason ", List.of(
            item(2L, "1.0000"), item(1L, "0.5000")
        ));
        SalesReturnCreateRequest reordered = new SalesReturnCreateRequest("reason", List.of(
            item(1L, "0.5"), item(2L, "1")
        ));

        assertEquals(hasher.hashReturn(44L, first), hasher.hashReturn(44L, reordered));
    }

    @Test
    void fieldBoundariesAndRefundReferencesAreIncludedInHashes() {
        String first = hasher.hashReturn(44L, new SalesReturnCreateRequest("a|1:RESTOCK", List.of(item(1L, "1"))));
        String changed = hasher.hashReturn(44L, new SalesReturnCreateRequest("a", List.of(item(1L, "1"))));
        assertNotEquals(first, changed);

        String firstRefund = hasher.hashRefund(91L,
            new RefundCreateRequest(PaymentMethod.CASH, new BigDecimal("1.0000"), "ref|x"));
        String secondRefund = hasher.hashRefund(91L,
            new RefundCreateRequest(PaymentMethod.CASH, new BigDecimal("1.0000"), "ref"));
        assertNotEquals(firstRefund, secondRefund);
    }

    private SalesReturnItemRequest item(Long saleItemId, String quantity) {
        return new SalesReturnItemRequest(saleItemId, new BigDecimal(quantity), ReturnDisposition.RESTOCK);
    }
}