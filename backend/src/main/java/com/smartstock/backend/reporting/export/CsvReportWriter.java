package com.smartstock.backend.reporting.export;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.util.List;

@Component
public class CsvReportWriter {

    public void writeHeader(Writer writer, List<String> headers) throws IOException {
        writeRow(writer, headers.stream().map(Object.class::cast).toList());
    }

    public void writeRow(Writer writer, List<?> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(formatCell(values.get(i)));
        }
        writer.write("\r\n");
    }

    public String formatCell(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal bd) {
            return bd.toPlainString();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        String text = sanitizeFormula(value.toString());
        return escapeRfc4180(text);
    }

    private String sanitizeFormula(String text) {
        if (text.isEmpty()) {
            return text;
        }
        char first = text.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + text;
        }
        return text;
    }

    private String escapeRfc4180(String text) {
        boolean needsQuotes = text.indexOf(',') >= 0
            || text.indexOf('"') >= 0
            || text.indexOf('\n') >= 0
            || text.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
