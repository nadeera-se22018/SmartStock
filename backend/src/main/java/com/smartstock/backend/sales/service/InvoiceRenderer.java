package com.smartstock.backend.sales.service;

import com.smartstock.backend.sales.dto.InvoiceLineResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class InvoiceRenderer {
    private static final int LINES_PER_PAGE = 45;

    public byte[] render(InvoiceResponse invoice) {
        List<String> lines = invoiceLines(invoice);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            for (int start = 0; start < lines.size(); start += LINES_PER_PAGE) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(bold, 16);
                    content.newLineAtOffset(50, 750);
                    content.showText(ascii(lines.get(start)));
                    content.setFont(regular, 10);
                    for (int index = start + 1; index < Math.min(start + LINES_PER_PAGE, lines.size()); index++) {
                        content.newLineAtOffset(0, -15);
                        content.showText(ascii(lines.get(index)));
                    }
                    content.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Invoice PDF could not be rendered.", exception);
        }
    }

    private List<String> invoiceLines(InvoiceResponse invoice) {
        List<String> lines = new ArrayList<>();
        lines.add("INVOICE " + invoice.invoiceNumber());
        lines.add("Issued: " + invoice.issuedAt());
        if (invoice.business().name() != null) lines.add("Business: " + invoice.business().name());
        if (invoice.business().address() != null) lines.add("Address: " + invoice.business().address());
        if (invoice.business().phone() != null) lines.add("Phone: " + invoice.business().phone());
        if (invoice.business().email() != null) lines.add("Email: " + invoice.business().email());
        if (invoice.customer() != null) {
            lines.add("Customer: " + invoice.customer().name());
            if (invoice.customer().email() != null) lines.add("Customer email: " + invoice.customer().email());
            if (invoice.customer().address() != null) lines.add("Customer address: " + invoice.customer().address());
        }
        lines.add("Items:");
        for (InvoiceLineResponse line : invoice.lines()) {
            lines.add(line.productSku() + " | " + line.productName() + " | qty " + line.quantity().toPlainString()
                + " | unit " + line.unitPrice().toPlainString() + " | discount "
                + line.discountAmount().toPlainString() + " | tax " + line.taxAmount().toPlainString()
                + " | total " + line.lineTotal().toPlainString());
        }
        lines.add("Subtotal: " + invoice.subtotal().toPlainString() + " " + invoice.currencyCode());
        lines.add("Discount: " + invoice.discountAmount().toPlainString());
        lines.add("Tax: " + invoice.taxAmount().toPlainString());
        lines.add("Total: " + invoice.totalAmount().toPlainString());
        lines.add("Paid: " + invoice.amountPaid().toPlainString());
        lines.add("Due: " + invoice.amountDue().toPlainString());
        if (!invoice.payments().isEmpty()) {
            lines.add("Payments:");
            invoice.payments().forEach(payment -> lines.add(
                payment.paymentMethod() + " | " + payment.amount().toPlainString()
                    + (payment.referenceNumber() == null ? "" : " | " + payment.referenceNumber())
            ));
        }
        return lines;
    }

    private String ascii(String value) {
        if (value == null) return "";
        StringBuilder safe = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            safe.append(character >= 32 && character <= 126 ? character : '?');
        }
        return safe.toString();
    }
}