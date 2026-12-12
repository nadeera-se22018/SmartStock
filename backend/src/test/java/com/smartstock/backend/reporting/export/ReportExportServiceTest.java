package com.smartstock.backend.reporting.export;

import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.ErrorCode;
import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.ReportFormat;
import com.smartstock.backend.reporting.dto.common.StockStatus;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryCriteria;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportCriteria;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionCriteria;
import com.smartstock.backend.reporting.export.ReportExportService.ExportResult;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.PurchasingReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.reporting.repository.StockMovementReportQueryRepository;
import com.smartstock.backend.reporting.service.ReportService;
import com.smartstock.backend.reporting.service.ReportingDateRangeResolver;
import com.smartstock.backend.reporting.service.ReportingSupport;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportServiceTest {
    @Mock private ReportService reportService;
    @Mock private SalesReportQueryRepository salesReportQueryRepository;
    @Mock private InventoryReportQueryRepository inventoryReportQueryRepository;
    @Mock private PurchasingReportQueryRepository purchasingReportQueryRepository;
    @Mock private StockMovementReportQueryRepository stockMovementReportQueryRepository;
    @Mock private BusinessSettingsRepository businessSettingsRepository;
    @Mock private PlatformTransactionManager transactionManager;

    private ReportExportService service;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(clock, 366);
        ReportingSupport support = new ReportingSupport(businessSettingsRepository);
        service = new ReportExportService(
            reportService,
            salesReportQueryRepository,
            inventoryReportQueryRepository,
            purchasingReportQueryRepository,
            stockMovementReportQueryRepository,
            resolver,
            support,
            new CsvReportWriter(),
            new PdfReportRenderer(2000),
            transactionManager,
            2, // batch size of 2 to verify multi-batch streaming
            5  // max CSV rows of 5 to verify limit check
        );
    }

    @Test
    void streamsCsvInMultipleBatchesWithoutBufferingFullDataset() throws Exception {
        LowStockCriteria criteria = new LowStockCriteria(null, null, false, null, null, null);
        when(inventoryReportQueryRepository.countLowStockProducts(criteria)).thenReturn(3L);
        Sort expectedSort = Sort.by(Sort.Direction.DESC, "shortfallQuantity");
        when(inventoryReportQueryRepository.findLowStockProducts(eq(criteria), eq(PageRequest.of(0, 2, expectedSort))))
            .thenReturn(List.of(row(1L, "SKU-1", "=Evil"), row(2L, "SKU-2", "Milk")));
        when(inventoryReportQueryRepository.findLowStockProducts(eq(criteria), eq(PageRequest.of(1, 2, expectedSort))))
            .thenReturn(List.of(row(3L, "SKU-3", "Bread")));

        ExportResult result = service.exportLowStock(criteria, ReportFormat.CSV);

        assertEquals("low-stock-2026-06-15.csv", result.filename());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        result.body().writeTo(out);
        String csv = out.toString(StandardCharsets.UTF_8);

        assertTrue(csv.contains("'=Evil"));
        assertTrue(csv.contains("SKU-2,Milk"));
        assertTrue(csv.contains("SKU-3,Bread"));
        verify(inventoryReportQueryRepository).findLowStockProducts(eq(criteria), eq(PageRequest.of(0, 2, expectedSort)));
        verify(inventoryReportQueryRepository).findLowStockProducts(eq(criteria), eq(PageRequest.of(1, 2, expectedSort)));
        verify(transactionManager, atLeast(3)).getTransaction(argThat(TransactionDefinition::isReadOnly));
    }

    @Test
    void rejectsCsvExceedingRowCapBeforeStreamingStarts() {
        LowStockCriteria criteria = new LowStockCriteria(null, null, false, null, null, null);
        when(inventoryReportQueryRepository.countLowStockProducts(criteria)).thenReturn(6L);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
            () -> service.exportLowStock(criteria, ReportFormat.CSV));
        assertEquals(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(), ex.getCode());
    }

    @Test
    void rejectsPdfExceedingRowCapBeforeRendering() {
        LowStockCriteria criteria = new LowStockCriteria(null, null, false, null, null, null);
        when(inventoryReportQueryRepository.countLowStockProducts(criteria)).thenReturn(2001L);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
            () -> service.exportLowStock(criteria, ReportFormat.PDF));
        assertEquals(ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(), ex.getCode());
    }

    @Test
    void rejectsPdfOnAllFourCsvOnlyReportsWithNotImplemented() {
        PurchaseHistoryCriteria purchaseCriteria = new PurchaseHistoryCriteria(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 15), null, null, null, null, null
        );
        assertThrows(FeatureNotImplementedException.class,
            () -> service.exportPurchaseHistory(purchaseCriteria, ReportFormat.PDF));
        assertThrows(FeatureNotImplementedException.class,
            () -> service.exportSupplierTransactions(
                new SupplierTransactionCriteria(null, null, null, null, null, null, null), ReportFormat.PDF));
        assertThrows(FeatureNotImplementedException.class,
            () -> service.exportSalesReturns(
                new SalesReturnReportCriteria(null, null, null, null, null, null, null, null, null), ReportFormat.PDF));
        assertThrows(FeatureNotImplementedException.class,
            () -> service.exportStockMovements(
                new StockMovementReportCriteria(null, null, null, null, null, null, null, null, null), ReportFormat.PDF));
    }

    @Test
    void rejectsMissingFormatParameter() {
        assertThrows(InvalidRequestException.class,
            () -> service.exportSalesSummary(null, null, null, null, null));
    }

    private LowStockProductRowResponse row(Long id, String sku, String name) {
        return new LowStockProductRowResponse(
            id, sku, name, "Grocery",
            new BigDecimal("1.0000"), new BigDecimal("1.0000"), new BigDecimal("5.0000"),
            new BigDecimal("4.0000"), StockStatus.LOW_STOCK,
            new BigDecimal("2.0000"), new BigDecimal("8.0000")
        );
    }
}
