package com.smartstock.backend.reporting.controller;

import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.ErrorCode;
import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.GlobalExceptionHandler;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.reporting.dto.common.ReportFormat;
import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.report.InventoryStockReportResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockSummaryResponse;
import com.smartstock.backend.reporting.dto.report.SalesSummaryReportResponse;
import com.smartstock.backend.reporting.export.ReportExportService;
import com.smartstock.backend.reporting.export.ReportExportService.ExportResult;
import com.smartstock.backend.reporting.service.ReportService;
import com.smartstock.backend.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
    controllers = ReportController.class,
    excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class)
)
@Import({GlobalExceptionHandler.class, ReportControllerTest.TestSecurityConfig.class})
class ReportControllerTest {

    @EnableMethodSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain testFilterChain(HttpSecurity http) throws Exception {
            return http
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .build();
        }
    }

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ReportService reportService;
    @MockitoBean private ReportExportService reportExportService;

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/reports/sales-summary"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/inventory-stock"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "INVENTORY_STAFF")
    void inventoryStaffAllowedOnlyOnInventoryAndStockMovementReports() throws Exception {
        when(reportService.getInventoryStock(any())).thenReturn(sampleInventoryReport());
        when(reportService.getLowStockProducts(any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));
        when(reportService.getStockMovements(any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));
        when(reportExportService.exportInventoryStock(any(), eq(ReportFormat.CSV))).thenReturn(new ExportResult(
            "inventory-stock-2026-06-15.csv",
            ReportExportService.TEXT_CSV_UTF8,
            out -> out.write("SKU\r\n".getBytes(StandardCharsets.UTF_8))
        ));

        mockMvc.perform(get("/api/reports/inventory-stock")).andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/low-stock")).andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/stock-movements")).andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/inventory-stock/export").param("format", "CSV"))
            .andExpect(status().isOk());

        for (String forbiddenPath : List.of(
            "/api/reports/sales-summary",
            "/api/reports/product-sales",
            "/api/reports/product-sales/export?format=CSV",
            "/api/reports/purchase-history",
            "/api/reports/supplier-transactions",
            "/api/reports/sales-returns",
            "/api/reports/gross-profit",
            "/api/reports/gross-profit/export?format=PDF",
            "/api/reports/sales-summary/export?format=CSV"
        )) {
            mockMvc.perform(get(forbiddenPath))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @WithMockUser(roles = "SALES_STAFF")
    void salesStaffDeniedOnAllReportingEndpoints() throws Exception {
        for (String path : List.of(
            "/api/reports/sales-summary",
            "/api/reports/product-sales",
            "/api/reports/inventory-stock",
            "/api/reports/inventory-stock/export?format=CSV",
            "/api/reports/low-stock",
            "/api/reports/purchase-history",
            "/api/reports/supplier-transactions",
            "/api/reports/sales-returns",
            "/api/reports/gross-profit",
            "/api/reports/stock-movements"
        )) {
            mockMvc.perform(get(path))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void csvAndPdfExportsSetContentTypeDispositionAndNoStoreCacheHeaders() throws Exception {
        when(reportExportService.exportSalesSummary(any(), any(), any(), any(), eq(ReportFormat.CSV)))
            .thenReturn(new ExportResult(
                "sales-summary-2026-06-01-to-2026-06-15.csv",
                ReportExportService.TEXT_CSV_UTF8,
                out -> out.write("Period,Net Sales\r\n2026-06-01,100.0000\r\n".getBytes(StandardCharsets.UTF_8))
            ));
        when(reportExportService.exportSalesSummary(any(), any(), any(), any(), eq(ReportFormat.PDF)))
            .thenReturn(new ExportResult(
                "sales-summary-2026-06-01-to-2026-06-15.pdf",
                MediaType.APPLICATION_PDF,
                out -> out.write("%PDF-1.4".getBytes(StandardCharsets.US_ASCII))
            ));

        MvcResult csvAsync = mockMvc.perform(get("/api/reports/sales-summary/export").param("format", "CSV"))
            .andExpect(request().asyncStarted())
            .andReturn();
        mockMvc.perform(asyncDispatch(csvAsync))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("sales-summary-2026-06-01-to-2026-06-15.csv")))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
            .andExpect(content().string(containsString("2026-06-01,100.0000")));

        MvcResult pdfAsync = mockMvc.perform(get("/api/reports/sales-summary/export").param("format", "PDF"))
            .andExpect(request().asyncStarted())
            .andReturn();
        mockMvc.perform(asyncDispatch(pdfAsync))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/pdf")))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("sales-summary-2026-06-01-to-2026-06-15.pdf")))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void exportLimitExceededReturns409AndCsvOnlyPdfReturns501AndBadFormatReturns400() throws Exception {
        when(reportExportService.exportInventoryStock(any(), eq(ReportFormat.PDF)))
            .thenThrow(new BusinessRuleException(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(), "Limit exceeded"));
        when(reportExportService.exportPurchaseHistory(any(), eq(ReportFormat.PDF)))
            .thenThrow(new FeatureNotImplementedException("PDF export is not supported"));

        mockMvc.perform(get("/api/reports/inventory-stock/export").param("format", "PDF"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("REPORT_EXPORT_LIMIT_EXCEEDED"));

        mockMvc.perform(get("/api/reports/purchase-history/export").param("format", "PDF"))
            .andExpect(status().isNotImplemented())
            .andExpect(jsonPath("$.code").value("NOT_IMPLEMENTED"));

        mockMvc.perform(get("/api/reports/sales-summary/export").param("format", "XLSX"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void salesSummaryEndpointReturnsOk() throws Exception {
        when(reportService.getSalesSummary(any(), any(), any(), any())).thenReturn(
            new SalesSummaryReportResponse(
                new ReportMetadataResponse(
                    Instant.parse("2026-06-15T10:00:00Z"),
                    LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 15), "UTC", "USD"
                ),
                TrendGranularity.DAY,
                0L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of()
            )
        );

        mockMvc.perform(get("/api/reports/sales-summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groupBy").value("DAY"));
    }

    private InventoryStockReportResponse sampleInventoryReport() {
        return new InventoryStockReportResponse(
            new ReportMetadataResponse(
                Instant.parse("2026-06-15T10:00:00Z"),
                LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 15), "UTC", "USD"
            ),
            new InventoryStockSummaryResponse(BigDecimal.ZERO, BigDecimal.ZERO, 0L),
            new PageResponse<>(List.of(), 0, 20, 0, 0)
        );
    }
}
