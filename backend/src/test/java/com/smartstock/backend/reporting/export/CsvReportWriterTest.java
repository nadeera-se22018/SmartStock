package com.smartstock.backend.reporting.export;

import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvReportWriterTest {
    private final CsvReportWriter writer = new CsvReportWriter();

    @Test
    void escapesCommasQuotesAndNewlinesPerRfc4180() throws Exception {
        StringWriter out = new StringWriter();
        writer.writeHeader(out, List.of("SKU", "Name", "Notes"));
        writer.writeRow(out, List.of("SKU-1", "Milk, \"Fresh\"", "Line 1\nLine 2"));

        assertEquals(
            "SKU,Name,Notes\r\nSKU-1,\"Milk, \"\"Fresh\"\"\",\"Line 1\nLine 2\"\r\n",
            out.toString()
        );
    }

    @Test
    void neutralizesSpreadsheetFormulaInjectionOnTextCellsWhilePreservingNegativeNumbers() throws Exception {
        StringWriter out = new StringWriter();
        writer.writeRow(out, Arrays.asList(
            "=CMD|' /C calc'!A0",
            "+SUM(A1:A2)",
            "-1+1",
            "@SUM(1+1)",
            "\tTAB",
            new BigDecimal("-42.5000"),
            null
        ));

        assertEquals(
            "'=CMD|' /C calc'!A0,'+SUM(A1:A2),'-1+1,'@SUM(1+1),'\tTAB,-42.5000,\r\n",
            out.toString()
        );
    }

    @Test
    void quotesFormulaCellContainingCommaAndQuotesAndPreservesUtf8AndPrimitives() throws Exception {
        StringWriter out = new StringWriter();
        writer.writeRow(out, Arrays.asList("=EVIL(\"a,b\")", "\rCR", "Café — naïve", -10, true));

        assertEquals(
            "\"'=EVIL(\"\"a,b\"\")\",\"'\rCR\",Café — naïve,-10,true\r\n",
            out.toString()
        );
    }
}
