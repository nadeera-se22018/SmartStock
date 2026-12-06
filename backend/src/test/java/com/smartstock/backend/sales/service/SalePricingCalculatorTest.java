package com.smartstock.backend.sales.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SalePricingCalculatorTest {
    private final SalePricingCalculator calculator = new SalePricingCalculator();

    @Test
    void calculatesDiscountAndTaxFromRoundedLineSubtotal() {
        SaleLineAmounts amounts = calculator.calculate(
            new BigDecimal("3.0000"),
            new BigDecimal("19.9950"),
            new BigDecimal("12.5000"),
            new BigDecimal("7.5000")
        );

        assertEquals(new BigDecimal("59.9850"), amounts.subtotal());
        assertEquals(new BigDecimal("7.4981"), amounts.discountAmount());
        assertEquals(new BigDecimal("3.9365"), amounts.taxAmount());
        assertEquals(new BigDecimal("56.4234"), amounts.total());
    }

    @Test
    void rejectsUnsupportedPrecisionAndRates() {
        assertThrows(InvalidRequestException.class, () -> calculator.calculate(
            new BigDecimal("1.00001"), BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO
        ));
        assertThrows(InvalidRequestException.class, () -> calculator.calculate(
            BigDecimal.ONE, BigDecimal.ONE, new BigDecimal("100.0001"), BigDecimal.ZERO
        ));
    }
}