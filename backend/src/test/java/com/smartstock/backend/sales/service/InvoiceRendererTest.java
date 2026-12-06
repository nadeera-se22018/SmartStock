package com.smartstock.backend.sales.service;

import com.smartstock.backend.sales.dto.InvoiceBusinessResponse;
import com.smartstock.backend.sales.dto.InvoiceLineResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvoiceRendererTest {
    @Test
    void rendersPersistedInvoiceSnapshotAsReadablePdfDocument() throws Exception {
        InvoiceResponse invoice = new InvoiceResponse(
            "INV-000042", Instant.parse("2026-12-06T10:00:00Z"), "USD",
            new InvoiceBusinessResponse("SmartStock", "1 Main Street", null, null), null,
            List.of(new InvoiceLineResponse("SKU-1", "Milk", new BigDecimal("2.0000"),
                new BigDecimal("3.0000"), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("6.0000"))),
            new BigDecimal("6.0000"), BigDecimal.ZERO, BigDecimal.ZERO,
            new BigDecimal("6.0000"), BigDecimal.ZERO, new BigDecimal("6.0000"), List.of()
        );

        byte[] pdf = new InvoiceRenderer().render(invoice);

        assertTrue(new String(pdf, 0, 5).startsWith("%PDF-"));
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(1, document.getNumberOfPages());
        }
    }
}