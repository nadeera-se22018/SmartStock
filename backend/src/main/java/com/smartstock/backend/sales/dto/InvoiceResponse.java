package com.smartstock.backend.sales.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record InvoiceResponse(
    String invoiceNumber,
    Instant issuedAt,
    String currencyCode,
    InvoiceBusinessResponse business,
    InvoiceCustomerResponse customer,
    List<InvoiceLineResponse> lines,
    BigDecimal subtotal,
    BigDecimal discountAmount,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    BigDecimal amountDue,
    List<PaymentResponse> payments
) {
}