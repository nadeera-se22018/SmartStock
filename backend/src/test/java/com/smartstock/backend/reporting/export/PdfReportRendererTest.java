package com.smartstock.backend.reporting.export;

import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.ErrorCode;
import com.smartstock.backend.reporting.export.PdfReportRenderer.PdfReportDocument;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfReportRendererTest {

    @Test
    void rendersMultiPagePdfWithRepeatingHeadersAndPageNumbers() throws Exception {
        PdfReportRenderer renderer = new PdfReportRenderer(2000);
        List<List<String>> rows = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            rows.add(List.of("SKU-" + i, "Product " + i, "10.0000", "250.0000"));
        }

        byte[] pdf = renderer.render(new PdfReportDocument(
            "SmartStock Store",
            "Inventory Stock Report",
            "As of: 2026-06-15 (UTC) | Currency: USD",
            Instant.parse("2026-06-15T10:00:00Z"),
            List.of("Total SKUs: 60 | Total Valuation: 15000.0000"),
            List.of("SKU", "Product", "On Hand", "Valuation"),
            rows
        ));

        assertTrue(new String(pdf, 0, 5).startsWith("%PDF-"));
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertTrue(doc.getNumberOfPages() >= 2, "Expected multi-page PDF");
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(1);
            String page1 = stripper.getText(doc);
            assertTrue(page1.contains("SmartStock Store"));
            assertTrue(page1.contains("Inventory Stock Report"));
            assertTrue(page1.contains("SKU"));
            assertTrue(page1.contains("Page 1 of " + doc.getNumberOfPages()));

            stripper.setStartPage(2);
            stripper.setEndPage(2);
            String page2 = stripper.getText(doc);
            assertTrue(page2.contains("SKU"), "Expected repeating table header on page 2");
            assertTrue(page2.contains("Page 2 of " + doc.getNumberOfPages()));
        }
    }

    @Test
    void rejectsExportExceedingMaxPdfRowLimit() {
        PdfReportRenderer renderer = new PdfReportRenderer(2);
        PdfReportDocument doc = new PdfReportDocument(
            "SmartStock Store",
            "Low-Stock Report",
            "As of: 2026-06-15",
            Instant.parse("2026-06-15T10:00:00Z"),
            List.of(),
            List.of("SKU"),
            List.of(List.of("A"), List.of("B"), List.of("C"))
        );

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> renderer.render(doc));
        assertEquals(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(), ex.getCode());
    }
}
