package com.smartstock.backend.sales.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class SalePricingCalculator {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int SCALE = 4;
    private static final int MAX_INTEGER_DIGITS = 15;

    public SaleLineAmounts calculate(
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal discountRate,
        BigDecimal taxRate
    ) {
        requireDecimal(quantity, "Quantity", true);
        requireDecimal(unitPrice, "Unit price", false);
        requireDecimal(discountRate, "Discount rate", false);
        requireDecimal(taxRate, "Tax rate", false);
        if (unitPrice.signum() < 0 || discountRate.signum() < 0 || discountRate.compareTo(HUNDRED) > 0
            || taxRate.signum() < 0 || taxRate.compareTo(HUNDRED) > 0) {
            throw new InvalidRequestException("Prices must be non-negative and rates must be between 0 and 100.");
        }

        BigDecimal subtotal = scaled(quantity.multiply(unitPrice));
        BigDecimal discount = scaled(subtotal.multiply(discountRate).divide(HUNDRED, SCALE + 8, RoundingMode.HALF_UP));
        BigDecimal taxable = subtotal.subtract(discount);
        BigDecimal tax = scaled(taxable.multiply(taxRate).divide(HUNDRED, SCALE + 8, RoundingMode.HALF_UP));
        BigDecimal total = scaled(taxable.add(tax));
        return new SaleLineAmounts(subtotal, discount, tax, total);
    }

    private BigDecimal scaled(BigDecimal amount) {
        BigDecimal result = amount.setScale(SCALE, RoundingMode.HALF_UP);
        requireDecimal(result, "Calculated amount", false);
        return result;
    }

    private void requireDecimal(BigDecimal value, String label, boolean positive) {
        if (value == null || value.scale() > SCALE
            || value.precision() - value.scale() > MAX_INTEGER_DIGITS
            || positive && value.signum() <= 0) {
            throw new InvalidRequestException(label + " is outside the supported DECIMAL(19,4) range.");
        }
    }
}