package com.smartstock.backend.reporting.controller;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.inventory.entity.StockMovementType;
import com.smartstock.backend.purchasing.dto.PurchaseStatus;
import com.smartstock.backend.reporting.dto.common.ReportFormat;
import com.smartstock.backend.reporting.dto.common.StockStatusFilter;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.report.GrossProfitReportResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockCriteria;
import com.smartstock.backend.reporting.dto.report.InventoryStockReportResponse;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryCriteria;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportCriteria;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesSummaryReportResponse;
import com.smartstock.backend.reporting.dto.report.StockMovementReportCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportRowResponse;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionCriteria;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionRowResponse;
import com.smartstock.backend.reporting.export.ReportExportService;
import com.smartstock.backend.reporting.export.ReportExportService.ExportResult;
import com.smartstock.backend.reporting.service.ReportService;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;
    private final ReportExportService reportExportService;

    public ReportController(ReportService reportService, ReportExportService reportExportService) {
        this.reportService = reportService;
        this.reportExportService = reportExportService;
    }

    @GetMapping("/sales-summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<SalesSummaryReportResponse> getSalesSummary(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) TrendGranularity groupBy,
        @RequestParam(required = false) String timezone
    ) {
        return ResponseEntity.ok(reportService.getSalesSummary(from, to, groupBy, timezone));
    }

    @GetMapping("/sales-summary/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportSalesSummary(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) TrendGranularity groupBy,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportSalesSummary(from, to, groupBy, timezone, format));
    }

    @GetMapping("/product-sales")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<PageResponse<ProductSalesRowResponse>> getProductSales(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Long productId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getProductSales(new ProductSalesCriteria(
            from, to, timezone, categoryId, productId, search, page, size, sort
        )));
    }

    @GetMapping("/product-sales/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportProductSales(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Long productId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportProductSales(
            new ProductSalesCriteria(from, to, timezone, categoryId, productId, search, null, null, sort),
            format
        ));
    }

    @GetMapping("/inventory-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<InventoryStockReportResponse> getInventoryStock(
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) StockStatusFilter stockStatus,
        @RequestParam(required = false) Boolean active,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getInventoryStock(new InventoryStockCriteria(
            categoryId, search, stockStatus, active, page, size, sort
        )));
    }

    @GetMapping("/inventory-stock/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<StreamingResponseBody> exportInventoryStock(
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) StockStatusFilter stockStatus,
        @RequestParam(required = false) Boolean active,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportInventoryStock(
            new InventoryStockCriteria(categoryId, search, stockStatus, active, null, null, sort),
            format
        ));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<PageResponse<LowStockProductRowResponse>> getLowStockProducts(
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Boolean outOfStockOnly,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getLowStockProducts(new LowStockCriteria(
            categoryId, search, outOfStockOnly, page, size, sort
        )));
    }

    @GetMapping("/low-stock/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<StreamingResponseBody> exportLowStockProducts(
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Boolean outOfStockOnly,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportLowStock(
            new LowStockCriteria(categoryId, search, outOfStockOnly, null, null, sort),
            format
        ));
    }

    @GetMapping("/purchase-history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<PageResponse<PurchaseHistoryRowResponse>> getPurchaseHistory(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long supplierId,
        @RequestParam(required = false) PurchaseStatus status,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getPurchaseHistory(new PurchaseHistoryCriteria(
            from, to, supplierId, status, page, size, sort
        )));
    }

    @GetMapping("/purchase-history/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportPurchaseHistory(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long supplierId,
        @RequestParam(required = false) PurchaseStatus status,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportPurchaseHistory(
            new PurchaseHistoryCriteria(from, to, supplierId, status, null, null, sort),
            format
        ));
    }

    @GetMapping("/supplier-transactions")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<PageResponse<SupplierTransactionRowResponse>> getSupplierTransactions(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long supplierId,
        @RequestParam(required = false) Boolean active,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getSupplierTransactions(new SupplierTransactionCriteria(
            from, to, supplierId, active, page, size, sort
        )));
    }

    @GetMapping("/supplier-transactions/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportSupplierTransactions(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long supplierId,
        @RequestParam(required = false) Boolean active,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportSupplierTransactions(
            new SupplierTransactionCriteria(from, to, supplierId, active, null, null, sort),
            format
        ));
    }

    @GetMapping("/sales-returns")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<PageResponse<SalesReturnReportRowResponse>> getSalesReturns(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long cashierId,
        @RequestParam(required = false) ReturnDisposition disposition,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getSalesReturns(new SalesReturnReportCriteria(
            from, to, timezone, cashierId, disposition, search, page, size, sort
        )));
    }

    @GetMapping("/sales-returns/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportSalesReturns(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long cashierId,
        @RequestParam(required = false) ReturnDisposition disposition,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportSalesReturns(
            new SalesReturnReportCriteria(from, to, timezone, cashierId, disposition, search, null, null, sort),
            format
        ));
    }

    @GetMapping("/gross-profit")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<GrossProfitReportResponse> getGrossProfitSummary(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) TrendGranularity groupBy,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long categoryId
    ) {
        return ResponseEntity.ok(reportService.getGrossProfitSummary(from, to, groupBy, timezone, categoryId));
    }

    @GetMapping("/gross-profit/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<StreamingResponseBody> exportGrossProfitSummary(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) TrendGranularity groupBy,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportGrossProfit(
            from, to, groupBy, timezone, categoryId, format
        ));
    }

    @GetMapping("/stock-movements")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<PageResponse<StockMovementReportRowResponse>> getStockMovements(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long productId,
        @RequestParam(required = false) StockMovementType movementType,
        @RequestParam(required = false) Long performedBy,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size,
        @RequestParam(required = false) String sort
    ) {
        return ResponseEntity.ok(reportService.getStockMovements(new StockMovementReportCriteria(
            from, to, timezone, productId, movementType, performedBy, page, size, sort
        )));
    }

    @GetMapping("/stock-movements/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<StreamingResponseBody> exportStockMovements(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Long productId,
        @RequestParam(required = false) StockMovementType movementType,
        @RequestParam(required = false) Long performedBy,
        @RequestParam(required = false) String sort,
        @RequestParam(required = false) ReportFormat format
    ) {
        return toDownloadResponse(reportExportService.exportStockMovements(
            new StockMovementReportCriteria(from, to, timezone, productId, movementType, performedBy, null, null, sort),
            format
        ));
    }

    private ResponseEntity<StreamingResponseBody> toDownloadResponse(ExportResult export) {
        ContentDisposition disposition = ContentDisposition.attachment()
            .filename(export.filename())
            .build();
        return ResponseEntity.ok()
            .contentType(export.contentType())
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .cacheControl(CacheControl.noStore())
            .body(export.body());
    }
}
