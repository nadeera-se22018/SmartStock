package com.smartstock.backend.reporting.export;

import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.ErrorCode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class PdfReportRenderer {
    private static final float MARGIN = 36f;
    private static final float LINE_HEIGHT = 13f;
    private static final float FOOTER_SPACE = 28f;
    private static final PDRectangle LANDSCAPE_A4 = new PDRectangle(
        PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()
    );

    public record PdfReportDocument(
        String businessName,
        String title,
        String filterSummary,
        Instant generatedAt,
        List<String> kpiLines,
        List<String> headers,
        List<List<String>> rows
    ) {
    }

    private final int maxPdfRows;

    @Autowired
    public PdfReportRenderer(
        @Value("${smartstock.reporting.export.max-pdf-rows:2000}") int maxPdfRows
    ) {
        this.maxPdfRows = maxPdfRows;
    }

    public int maxPdfRows() {
        return maxPdfRows;
    }

    public byte[] render(PdfReportDocument report) {
        if (report.rows().size() > maxPdfRows) {
            throw new BusinessRuleException(
                ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(),
                "PDF export exceeds the maximum of " + maxPdfRows + " rows. Narrow filters or export as CSV."
            );
        }

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            float usableWidth = LANDSCAPE_A4.getWidth() - (2 * MARGIN);
            int columnCount = Math.max(1, report.headers().size());
            float colWidth = usableWidth / columnCount;

            List<List<String>> rows = report.rows();
            int rowIndex = 0;
            boolean firstPage = true;

            do {
                PDPage page = new PDPage(LANDSCAPE_A4);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    float y = LANDSCAPE_A4.getHeight() - MARGIN;

                    if (firstPage) {
                        y = drawTextLine(content, bold, 14, MARGIN, y, report.businessName(), 18f);
                        y = drawTextLine(content, bold, 12, MARGIN, y, report.title(), 16f);
                        y = drawTextLine(content, regular, 9, MARGIN, y, report.filterSummary(), 13f);
                        y = drawTextLine(content, regular, 9, MARGIN, y, "Generated at: " + report.generatedAt(), 16f);

                        if (report.kpiLines() != null && !report.kpiLines().isEmpty()) {
                            y = drawTextLine(content, bold, 9, MARGIN, y, "Summary:", 13f);
                            for (String kpi : report.kpiLines()) {
                                y = drawTextLine(content, regular, 9, MARGIN + 8f, y, kpi, 13f);
                            }
                            y -= 6f;
                        }
                        firstPage = false;
                    } else {
                        y = drawTextLine(content, bold, 11, MARGIN, y, report.businessName() + " - " + report.title(), 18f);
                    }

                    // Repeating table header on every page
                    y = drawTableRow(content, bold, 8, y, colWidth, report.headers());
                    y -= 4f;

                    if (rows.isEmpty()) {
                        drawTextLine(content, regular, 9, MARGIN, y, "No records matched the selected filters.", LINE_HEIGHT);
                        break;
                    }

                    while (rowIndex < rows.size() && y > MARGIN + FOOTER_SPACE) {
                        y = drawTableRow(content, regular, 8, y, colWidth, rows.get(rowIndex));
                        rowIndex++;
                    }
                }
            } while (rowIndex < rows.size());

            // Second pass: add "Page X of Y" footer on every page
            int totalPages = document.getNumberOfPages();
            for (int pageIdx = 0; pageIdx < totalPages; pageIdx++) {
                PDPage page = document.getPage(pageIdx);
                try (PDPageContentStream footer = new PDPageContentStream(
                    document, page, PDPageContentStream.AppendMode.APPEND, true, true
                )) {
                    String label = "Page " + (pageIdx + 1) + " of " + totalPages;
                    drawTextLine(footer, regular, 8, MARGIN, MARGIN - 10f, label, 0f);
                }
            }

            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Report PDF could not be rendered.", exception);
        }
    }

    private float drawTextLine(
        PDPageContentStream content, PDType1Font font, float fontSize,
        float x, float y, String text, float advance
    ) throws IOException {
        content.beginText();
        content.setFont(font, fontSize);
        content.newLineAtOffset(x, y);
        content.showText(ascii(text));
        content.endText();
        return y - advance;
    }

    private float drawTableRow(
        PDPageContentStream content, PDType1Font font, float fontSize,
        float y, float colWidth, List<String> cells
    ) throws IOException {
        int maxChars = Math.max(6, (int) (colWidth / (fontSize * 0.55f)));
        for (int i = 0; i < cells.size(); i++) {
            String cell = truncate(ascii(cells.get(i)), maxChars);
            content.beginText();
            content.setFont(font, fontSize);
            content.newLineAtOffset(MARGIN + (i * colWidth), y);
            content.showText(cell);
            content.endText();
        }
        return y - LINE_HEIGHT;
    }

    private String truncate(String text, int maxChars) {
        if (text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, Math.max(1, maxChars - 2)) + "..";
    }

    private String ascii(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder safe = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            safe.append(ch >= 32 && ch <= 126 ? ch : '?');
        }
        return safe.toString();
    }

    public static List<String> toStringCells(List<?> values) {
        List<String> cells = new ArrayList<>(values.size());
        for (Object value : values) {
            cells.add(value == null ? "" : value.toString());
        }
        return cells;
    }
}
