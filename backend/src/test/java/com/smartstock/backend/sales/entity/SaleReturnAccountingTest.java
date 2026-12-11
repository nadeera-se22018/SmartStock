package com.smartstock.backend.sales.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SaleReturnAccountingTest {
    @Test
    void returnCreditsReduceAmountDueAndRefundsRestoreOnlyPaidBalance() {
        Sale sale = new Sale(
            null, null, "INV-000042", null, null,
            amount("100.0000"), amount("0.0000"), amount("0.0000"), amount("100.0000"),
            "USD", "SmartStock", null, null, null, null, null, null, null
        );
        sale.recordAmountPaid(amount("50.0000"));

        sale.recordReturn(amount("60.0000"), false);

        assertEquals(SaleStatus.PARTIALLY_RETURNED, sale.getStatus());
        assertEquals(amount("0.0000"), sale.getAmountDue());

        sale.recordRefund(amount("20.0000"));

        assertEquals(amount("10.0000"), sale.getAmountDue());
        assertEquals(amount("60.0000"), sale.getAmountReturned());
        assertEquals(amount("20.0000"), sale.getAmountRefunded());

        sale.recordReturn(amount("40.0000"), true);

        assertEquals(SaleStatus.RETURNED, sale.getStatus());
        assertEquals(amount("0.0000"), sale.getAmountDue());
    }

    private BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}