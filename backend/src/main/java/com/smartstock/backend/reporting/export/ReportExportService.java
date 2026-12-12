package com.smartstock.backend.reporting.export;

import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.ErrorCode;
import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.ReportFormat;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.report.GrossProfitPeriodRowResponse;
import com.smartstock.backend.reporting.dto.report.GrossProfitReportResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockCriteria;
import com.smartstock.backend.reporting.dto.report.InventoryStockRowResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockSummaryResponse;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryCriteria;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportCriteria;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesSummaryReportResponse;
import com.smartstock.backend.reporting.dto.report.SalesSummaryRowResponse;
import com.smartstock.backend.reporting.dto.report.StockMovementReportCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportRowResponse;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionCriteria;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionRowResponse;
import com.smartstock.backend.reporting.export.PdfReportRenderer.PdfReportDocument;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.PurchasingReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.reporting.repository.StockMovementReportQueryRepository;
import com.smartstock.backend.reporting.service.ReportService;
import com.smartstock.backend.reporting.service.ReportingDateRangeResolver;
import com.smartstock.backend.reporting.service.ReportingSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@Service
public class ReportExportService {
    public static final MediaType TEXT_CSV_UTF8 = MediaType.parseMediaType("text/csv; charset=UTF-8");

    public record ExportResult(String filename, MediaType contentType, StreamingResponseBody body) {
    }

    private final ReportService reportService;
    private final SalesReportQueryRepository salesReportQueryRepository;
    private final InventoryReportQueryRepository inventoryReportQueryRepository;
    private final PurchasingReportQueryRepository purchasingReportQueryRepository;
    private final StockMovementReportQueryRepository stockMovementReportQueryRepository;
    private final ReportingDateRangeResolver dateRangeResolver;
    private final ReportingSupport reportingSupport;
    private final CsvReportWriter csvReportWriter;
    private final PdfReportRenderer pdfReportRenderer;
    private final TransactionTemplate readOnlyTx;
    private final int csvBatchSize;
    private final long maxCsvRows;

    public ReportExportService(
        ReportService reportService,
        SalesReportQueryRepository salesReportQueryRepository,
        InventoryReportQueryRepository inventoryReportQueryRepository,
        PurchasingReportQueryRepository purchasingReportQueryRepository,
        StockMovementReportQueryRepository stockMovementReportQueryRepository,
        ReportingDateRangeResolver dateRangeResolver,
        ReportingSupport reportingSupport,
        CsvReportWriter csvReportWriter,
        PdfReportRenderer pdfReportRenderer,
        PlatformTransactionManager transactionManager,
        @Value("${smartstock.reporting.export.csv-batch-size:500}") int csvBatchSize,
        @Value("${smartstock.reporting.export.max-csv-rows:100000}") long maxCsvRows
    ) {
        this.reportService = reportService;
        this.salesReportQueryRepository = salesReportQueryRepository;
        this.inventoryReportQueryRepository = inventoryReportQueryRepository;
        this.purchasingReportQueryRepository = purchasingReportQueryRepository;
        this.stockMovementReportQueryRepository = stockMovementReportQueryRepository;
        this.dateRangeResolver = dateRangeResolver;
        this.reportingSupport = reportingSupport;
        this.csvReportWriter = csvReportWriter;
        this.pdfReportRenderer = pdfReportRenderer;
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
        this.csvBatchSize = csvBatchSize;
        this.maxCsvRows = maxCsvRows;
    }

    public ExportResult exportSalesSummary(
        LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone, ReportFormat format
    ) {
        ReportFormat resolvedFormat = requireFormat(format);
        SalesSummaryReportResponse report = reportService.getSalesSummary(from, to, groupBy, timezone);
        String slug = rangeFilename("sales-summary", report.metadata().from(), report.metadata().to(), resolvedFormat);

        List<String> headers = List.of(
            "Period", "Start", "End", "Sales Count", "Gross Sales", "Discount",
            "Tax", "Returns Credited", "Net Sales", "Collected", "Refunds Paid", "Net Collected"
        );
        List<List<Object>> rows = report.rows().stream()
            .map(this::salesSummaryRow)
            .toList();

        if (resolvedFormat == ReportFormat.CSV) {
            enforceCsvLimit(rows.size());
            return csvInMemoryResult(slug, headers, rows);
        }
        String businessName = readBusinessName();
        List<String> kpis = List.of(
            "Sales Count: " + report.totalSalesCount()
                + " | Gross Sales: " + report.totalGrossSales().toPlainString()
                + " | Returns: " + report.totalReturnsCredited().toPlainString()
                + " | Net Sales: " + report.totalNetSales().toPlainString(),
            "Collected: " + report.totalAmountCollected().toPlainString()
                + " | Refunds Paid: " + report.totalRefundsPaid().toPlainString()
                + " | Net Collected: " + report.totalNetCollected().toPlainString()
        );
        return pdfResult(slug, new PdfReportDocument(
            businessName,
            "Sales Summary Report (" + report.groupBy() + ")",
            "Range: " + report.metadata().from() + " to " + report.metadata().to()
                + " | Timezone: " + report.metadata().timezone()
                + " | Currency: " + report.metadata().currencyCode(),
            report.metadata().generatedAt(),
            kpis,
            headers,
            rows.stream().map(PdfReportRenderer::toStringCells).toList()
        ));
    }

    public ExportResult exportProductSales(ProductSalesCriteria criteria, ReportFormat format) {
        ReportFormat resolvedFormat = requireFormat(format);
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.PRODUCT_SALES_SORTS, "netSales,desc");
        long total = readOnly(() -> salesReportQueryRepository.countProductSales(range, criteria));
        String slug = rangeFilename("product-sales", range.from(), range.to(), resolvedFormat);

        List<String> headers = List.of(
            "SKU", "Product", "Category", "Units Sold", "Units Returned", "Net Units",
            "Gross Rev Ex Tax", "Tax", "Gross Sales", "Returns", "Net Sales", "Est. COGS", "Gross Profit"
        );

        if (resolvedFormat == ReportFormat.CSV) {
            enforceCsvLimit(total);
            return csvStreamedResult(
                slug, headers, total, sort,
                pageable -> salesReportQueryRepository.findProductSales(range, criteria, pageable),
                this::productSalesRow
            );
        }
        enforcePdfLimit(total);
        List<ProductSalesRowResponse> allRows = readOnly(
            () -> salesReportQueryRepository.findProductSales(range, criteria, PageRequest.of(0, (int) Math.max(1, total), sort))
        );
        return pdfResult(slug, new PdfReportDocument(
            readBusinessName(),
            "Product-wise Sales Report",
            "Range: " + range.from() + " to " + range.to()
                + " | Timezone: " + range.zoneId().getId()
                + " | Currency: " + readCurrencyCode(),
            dateRangeResolver.now(),
            List.of("Total Products: " + total),
            headers,
            allRows.stream().map(row -> PdfReportRenderer.toStringCells(productSalesRow(row))).toList()
        ));
    }

    public ExportResult exportInventoryStock(InventoryStockCriteria criteria, ReportFormat format) {
        ReportFormat resolvedFormat = requireFormat(format);
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.INVENTORY_STOCK_SORTS, "productName,asc");
        InventoryStockSummaryResponse summary = readOnly(() -> inventoryReportQueryRepository.fetchInventoryStockSummary(criteria));
        long total = summary.totalSkus();
        Instant now = dateRangeResolver.now();
        LocalDate asOf = LocalDate.ofInstant(now, ZoneOffset.UTC);
        String slug = pointInTimeFilename("inventory-stock", asOf, resolvedFormat);

        List<String> headers = List.of(
            "SKU", "Barcode", "Product", "Category", "Unit", "Active",
            "On Hand", "Reserved", "Available", "Reorder", "Cost", "Selling", "Valuation", "Status"
        );

        if (resolvedFormat == ReportFormat.CSV) {
            enforceCsvLimit(total);
            return csvStreamedResult(
                slug, headers, total, sort,
                pageable -> inventoryReportQueryRepository.findInventoryStock(criteria, pageable),
                this::inventoryStockRow
            );
        }
        enforcePdfLimit(total);
        List<InventoryStockRowResponse> allRows = readOnly(
            () -> inventoryReportQueryRepository.findInventoryStock(criteria, PageRequest.of(0, (int) Math.max(1, total), sort))
        );
        return pdfResult(slug, new PdfReportDocument(
            readBusinessName(),
            "Inventory Stock Report",
            "As of: " + asOf + " (UTC) | Currency: " + readCurrencyCode(),
            now,
            List.of(
                "Total SKUs: " + summary.totalSkus()
                    + " | Total Cost Valuation: " + summary.totalValuation().toPlainString()
                    + " | Total Retail Value: " + summary.totalRetailValue().toPlainString()
            ),
            headers,
            allRows.stream().map(row -> PdfReportRenderer.toStringCells(inventoryStockRow(row))).toList()
        ));
    }

    public ExportResult exportLowStock(LowStockCriteria criteria, ReportFormat format) {
        ReportFormat resolvedFormat = requireFormat(format);
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.LOW_STOCK_SORTS, "shortfallQuantity,desc");
        long total = readOnly(() -> inventoryReportQueryRepository.countLowStockProducts(criteria));
        Instant now = dateRangeResolver.now();
        LocalDate asOf = LocalDate.ofInstant(now, ZoneOffset.UTC);
        String slug = pointInTimeFilename("low-stock", asOf, resolvedFormat);

        List<String> headers = List.of(
            "SKU", "Product", "Category", "On Hand", "Available",
            "Reorder Level", "Shortfall", "Status", "Cost Price", "Est. Reorder Cost"
        );

        if (resolvedFormat == ReportFormat.CSV) {
            enforceCsvLimit(total);
            return csvStreamedResult(
                slug, headers, total, sort,
                pageable -> inventoryReportQueryRepository.findLowStockProducts(criteria, pageable),
                this::lowStockRow
            );
        }
        enforcePdfLimit(total);
        List<LowStockProductRowResponse> allRows = readOnly(
            () -> inventoryReportQueryRepository.findLowStockProducts(criteria, PageRequest.of(0, (int) Math.max(1, total), sort))
        );
        return pdfResult(slug, new PdfReportDocument(
            readBusinessName(),
            "Low-Stock Products Report",
            "As of: " + asOf + " (UTC) | Currency: " + readCurrencyCode(),
            now,
            List.of("Low-Stock Products: " + total),
            headers,
            allRows.stream().map(row -> PdfReportRenderer.toStringCells(lowStockRow(row))).toList()
        ));
    }

    public ExportResult exportPurchaseHistory(PurchaseHistoryCriteria criteria, ReportFormat format) {
        requireCsvOnly("purchase-history", format);
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), "UTC");
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.PURCHASE_HISTORY_SORTS, "orderDate,desc");
        long total = readOnly(() -> purchasingReportQueryRepository.countPurchaseHistory(range.from(), range.to(), criteria));
        enforceCsvLimit(total);

        List<String> headers = List.of(
            "PO Number", "Supplier", "Status", "Order Date", "Expected Date",
            "Items", "Ordered Qty", "Received Qty", "Subtotal", "Tax", "Total", "Created By"
        );
        String slug = rangeFilename("purchase-history", range.from(), range.to(), ReportFormat.CSV);
        return csvStreamedResult(
            slug, headers, total, sort,
            pageable -> purchasingReportQueryRepository.findPurchaseHistory(range.from(), range.to(), criteria, pageable),
            this::purchaseHistoryRow
        );
    }

    public ExportResult exportSupplierTransactions(SupplierTransactionCriteria criteria, ReportFormat format) {
        requireCsvOnly("supplier-transactions", format);
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), "UTC");
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.SUPPLIER_TRANSACTION_SORTS, "totalOrderedAmount,desc");
        long total = readOnly(() -> purchasingReportQueryRepository.countSupplierTransactions(range.from(), range.to(), criteria));
        enforceCsvLimit(total);

        List<String> headers = List.of(
            "Supplier ID", "Supplier Name", "Active", "Total Orders", "Outstanding Orders",
            "Received Orders", "Cancelled Orders", "Total Ordered Amount", "Outstanding Amount",
            "Goods Receipts", "Last Order Date"
        );
        String slug = rangeFilename("supplier-transactions", range.from(), range.to(), ReportFormat.CSV);
        return csvStreamedResult(
            slug, headers, total, sort,
            pageable -> purchasingReportQueryRepository.findSupplierTransactions(range.from(), range.to(), criteria, pageable),
            this::supplierTransactionRow
        );
    }

    public ExportResult exportSalesReturns(SalesReturnReportCriteria criteria, ReportFormat format) {
        requireCsvOnly("sales-returns", format);
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.SALES_RETURN_SORTS, "returnedAt,desc");
        long total = readOnly(() -> salesReportQueryRepository.countSalesReturns(range, criteria));
        enforceCsvLimit(total);

        List<String> headers = List.of(
            "Return Number", "Invoice Number", "Returned At", "Reason", "Processed By",
            "Total Returned Qty", "Restocked Qty", "Non-Restocked Qty",
            "Return Value", "Refunded Amount", "Unrefunded Credit"
        );
        String slug = rangeFilename("sales-returns", range.from(), range.to(), ReportFormat.CSV);
        return csvStreamedResult(
            slug, headers, total, sort,
            pageable -> salesReportQueryRepository.findSalesReturns(range, criteria, pageable),
            this::salesReturnRow
        );
    }

    public ExportResult exportGrossProfit(
        LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone, Long categoryId, ReportFormat format
    ) {
        ReportFormat resolvedFormat = requireFormat(format);
        GrossProfitReportResponse report = reportService.getGrossProfitSummary(from, to, groupBy, timezone, categoryId);
        String slug = rangeFilename("gross-profit", report.metadata().from(), report.metadata().to(), resolvedFormat);

        List<String> headers = List.of(
            "Period", "Start", "End", "Gross Rev Ex Tax", "Returned Rev Ex Tax",
            "Net Rev Ex Tax", "Gross COGS", "Restocked COGS", "Net COGS", "Gross Profit", "Margin %"
        );
        List<List<Object>> rows = report.periods().stream()
            .map(this::grossProfitRow)
            .toList();

        if (resolvedFormat == ReportFormat.CSV) {
            enforceCsvLimit(rows.size());
            return csvInMemoryResult(slug, headers, rows);
        }
        List<String> kpis = List.of(
            "Net Revenue Ex Tax: " + report.netRevenueExTax().toPlainString()
                + " | Net COGS: " + report.netCogs().toPlainString(),
            "Gross Profit Estimate: " + report.grossProfitEstimate().toPlainString()
                + " | Gross Margin: " + report.grossMarginPercent().toPlainString() + "%"
        );
        return pdfResult(slug, new PdfReportDocument(
            readBusinessName(),
            "Gross Profit Summary Report (" + report.groupBy() + ")",
            "Range: " + report.metadata().from() + " to " + report.metadata().to()
                + " | Timezone: " + report.metadata().timezone()
                + " | Currency: " + report.metadata().currencyCode()
                + (categoryId == null ? "" : " | Category ID: " + categoryId),
            report.metadata().generatedAt(),
            kpis,
            headers,
            rows.stream().map(PdfReportRenderer::toStringCells).toList()
        ));
    }

    public ExportResult exportStockMovements(StockMovementReportCriteria criteria, ReportFormat format) {
        requireCsvOnly("stock-movements", format);
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Sort sort = reportingSupport.parseSort(criteria.sort(), ReportingSupport.STOCK_MOVEMENT_SORTS, "createdAt,desc");
        long total = readOnly(() -> stockMovementReportQueryRepository.countStockMovements(range, criteria));
        enforceCsvLimit(total);

        List<String> headers = List.of(
            "Movement ID", "Created At", "SKU", "Product", "Movement Type",
            "Quantity", "Qty Before", "Qty After", "Ref Type", "Ref ID", "Reason", "Performed By"
        );
        String slug = rangeFilename("stock-movements", range.from(), range.to(), ReportFormat.CSV);
        return csvStreamedResult(
            slug, headers, total, sort,
            pageable -> stockMovementReportQueryRepository.findStockMovements(range, criteria, pageable),
            this::stockMovementRow
        );
    }

    private ReportFormat requireFormat(ReportFormat format) {
        if (format == null) {
            throw new InvalidRequestException("Query parameter 'format' is required (CSV or PDF).");
        }
        return format;
    }

    private void requireCsvOnly(String reportSlug, ReportFormat format) {
        ReportFormat resolved = requireFormat(format);
        if (resolved == ReportFormat.PDF) {
            throw new FeatureNotImplementedException(
                "PDF export is not supported for '" + reportSlug + "'. Use format=CSV."
            );
        }
    }

    private void enforceCsvLimit(long totalRows) {
        if (totalRows > maxCsvRows) {
            throw new BusinessRuleException(
                ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(),
                "CSV export exceeds the maximum of " + maxCsvRows + " rows. Narrow your filters."
            );
        }
    }

    private void enforcePdfLimit(long totalRows) {
        if (totalRows > pdfReportRenderer.maxPdfRows()) {
            throw new BusinessRuleException(
                ErrorCode.REPORT_EXPORT_LIMIT_EXCEEDED.name(),
                "PDF export exceeds the maximum of " + pdfReportRenderer.maxPdfRows() + " rows. Narrow filters or export as CSV."
            );
        }
    }

    private ExportResult csvInMemoryResult(String filename, List<String> headers, List<List<Object>> rows) {
        StreamingResponseBody body = outputStream -> {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
            csvReportWriter.writeHeader(writer, headers);
            for (List<Object> row : rows) {
                csvReportWriter.writeRow(writer, row);
            }
            writer.flush();
        };
        return new ExportResult(filename, TEXT_CSV_UTF8, body);
    }

    private <T> ExportResult csvStreamedResult(
        String filename,
        List<String> headers,
        long totalRows,
        Sort sort,
        Function<Pageable, List<T>> batchFetcher,
        Function<T, List<Object>> rowMapper
    ) {
        StreamingResponseBody body = outputStream -> {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
            csvReportWriter.writeHeader(writer, headers);
            writer.flush();
            if (totalRows == 0) {
                return;
            }
            int batchSize = Math.max(1, csvBatchSize);
            int totalPages = (int) Math.ceil((double) totalRows / batchSize);
            for (int page = 0; page < totalPages; page++) {
                Pageable pageable = PageRequest.of(page, batchSize, sort);
                List<T> batch = readOnly(() -> batchFetcher.apply(pageable));
                if (batch == null || batch.isEmpty()) {
                    break;
                }
                for (T item : batch) {
                    csvReportWriter.writeRow(writer, rowMapper.apply(item));
                }
                writer.flush();
            }
        };
        return new ExportResult(filename, TEXT_CSV_UTF8, body);
    }

    private ExportResult pdfResult(String filename, PdfReportDocument document) {
        byte[] pdfBytes = pdfReportRenderer.render(document);
        StreamingResponseBody body = outputStream -> {
            outputStream.write(pdfBytes);
            outputStream.flush();
        };
        return new ExportResult(filename, MediaType.APPLICATION_PDF, body);
    }

    private <T> T readOnly(java.util.function.Supplier<T> supplier) {
        return readOnlyTx.execute(status -> supplier.get());
    }

    private String readBusinessName() {
        return readOnly(reportingSupport::businessName);
    }

    private String readCurrencyCode() {
        return readOnly(reportingSupport::currencyCode);
    }

    private String rangeFilename(String slug, LocalDate from, LocalDate to, ReportFormat format) {
        return slug + "-" + from + "-to-" + to + "." + format.name().toLowerCase();
    }

    private String pointInTimeFilename(String slug, LocalDate asOf, ReportFormat format) {
        return slug + "-" + asOf + "." + format.name().toLowerCase();
    }

    private List<Object> salesSummaryRow(SalesSummaryRowResponse row) {
        return List.of(
            row.periodKey(), row.periodStart().toString(), row.periodEnd().toString(),
            row.salesCount(), row.grossSales(), row.discountTotal(), row.taxTotal(),
            row.returnsCredited(), row.netSales(), row.amountCollected(),
            row.refundsPaid(), row.netCollected()
        );
    }

    private List<Object> productSalesRow(ProductSalesRowResponse row) {
        List<Object> cells = new ArrayList<>(13);
        cells.add(row.sku());
        cells.add(row.productName());
        cells.add(row.categoryName());
        cells.add(row.unitsSold());
        cells.add(row.unitsReturned());
        cells.add(row.netUnitsSold());
        cells.add(row.grossRevenueExTax());
        cells.add(row.taxAmount());
        cells.add(row.grossSales());
        cells.add(row.returnsCredited());
        cells.add(row.netSales());
        cells.add(row.estimatedCogs());
        cells.add(row.grossProfitEstimate());
        return cells;
    }

    private List<Object> inventoryStockRow(InventoryStockRowResponse row) {
        List<Object> cells = new ArrayList<>(14);
        cells.add(row.sku());
        cells.add(row.barcode());
        cells.add(row.productName());
        cells.add(row.categoryName());
        cells.add(row.unit());
        cells.add(row.active());
        cells.add(row.quantityOnHand());
        cells.add(row.quantityReserved());
        cells.add(row.availableQuantity());
        cells.add(row.reorderLevel());
        cells.add(row.costPrice());
        cells.add(row.sellingPrice());
        cells.add(row.stockValuation());
        cells.add(row.stockStatus().name());
        return cells;
    }

    private List<Object> lowStockRow(LowStockProductRowResponse row) {
        List<Object> cells = new ArrayList<>(10);
        cells.add(row.sku());
        cells.add(row.productName());
        cells.add(row.categoryName());
        cells.add(row.quantityOnHand());
        cells.add(row.availableQuantity());
        cells.add(row.reorderLevel());
        cells.add(row.shortfallQuantity());
        cells.add(row.stockStatus().name());
        cells.add(row.costPrice());
        cells.add(row.estimatedReorderCost());
        return cells;
    }

    private List<Object> purchaseHistoryRow(PurchaseHistoryRowResponse row) {
        List<Object> cells = new ArrayList<>(12);
        cells.add(row.orderNumber());
        cells.add(row.supplierName());
        cells.add(row.status());
        cells.add(row.orderDate() == null ? null : row.orderDate().toString());
        cells.add(row.expectedDate() == null ? null : row.expectedDate().toString());
        cells.add(row.itemCount());
        cells.add(row.totalOrderedQuantity());
        cells.add(row.totalReceivedQuantity());
        cells.add(row.subtotal());
        cells.add(row.taxAmount());
        cells.add(row.totalAmount());
        cells.add(row.createdByUsername());
        return cells;
    }

    private List<Object> supplierTransactionRow(SupplierTransactionRowResponse row) {
        List<Object> cells = new ArrayList<>(11);
        cells.add(row.supplierId());
        cells.add(row.supplierName());
        cells.add(row.active());
        cells.add(row.totalOrderCount());
        cells.add(row.outstandingOrderCount());
        cells.add(row.receivedOrderCount());
        cells.add(row.cancelledOrderCount());
        cells.add(row.totalOrderedAmount());
        cells.add(row.outstandingAmount());
        cells.add(row.goodsReceiptCount());
        cells.add(row.lastOrderDate() == null ? null : row.lastOrderDate().toString());
        return cells;
    }

    private List<Object> salesReturnRow(SalesReturnReportRowResponse row) {
        List<Object> cells = new ArrayList<>(11);
        cells.add(row.returnNumber());
        cells.add(row.invoiceNumber());
        cells.add(row.returnedAt() == null ? null : row.returnedAt().toString());
        cells.add(row.reason());
        cells.add(row.processedByUsername());
        cells.add(row.totalReturnedQuantity());
        cells.add(row.restockedQuantity());
        cells.add(row.nonRestockedQuantity());
        cells.add(row.returnValueAmount());
        cells.add(row.refundedAmount());
        cells.add(row.unrefundedCredit());
        return cells;
    }

    private List<Object> grossProfitRow(GrossProfitPeriodRowResponse row) {
        return List.of(
            row.periodKey(), row.periodStart().toString(), row.periodEnd().toString(),
            row.grossRevenueExTax(), row.returnedRevenueExTax(), row.netRevenueExTax(),
            row.grossCogs(), row.restockedCogs(), row.netCogs(),
            row.grossProfitEstimate(), row.grossMarginPercent()
        );
    }

    private List<Object> stockMovementRow(StockMovementReportRowResponse row) {
        List<Object> cells = new ArrayList<>(12);
        cells.add(row.movementId());
        cells.add(row.createdAt() == null ? null : row.createdAt().toString());
        cells.add(row.sku());
        cells.add(row.productName());
        cells.add(row.movementType());
        cells.add(row.quantity());
        cells.add(row.quantityBefore());
        cells.add(row.quantityAfter());
        cells.add(row.referenceType());
        cells.add(row.referenceId());
        cells.add(row.reason());
        cells.add(row.performedByUsername());
        return cells;
    }
}
