package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.web.PageResponse;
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

import java.time.LocalDate;

public interface ReportService {
    SalesSummaryReportResponse getSalesSummary(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone);

    PageResponse<ProductSalesRowResponse> getProductSales(ProductSalesCriteria criteria);

    InventoryStockReportResponse getInventoryStock(InventoryStockCriteria criteria);

    PageResponse<LowStockProductRowResponse> getLowStockProducts(LowStockCriteria criteria);

    PageResponse<PurchaseHistoryRowResponse> getPurchaseHistory(PurchaseHistoryCriteria criteria);

    PageResponse<SupplierTransactionRowResponse> getSupplierTransactions(SupplierTransactionCriteria criteria);

    PageResponse<SalesReturnReportRowResponse> getSalesReturns(SalesReturnReportCriteria criteria);

    GrossProfitReportResponse getGrossProfitSummary(
        LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone, Long categoryId
    );

    PageResponse<StockMovementReportRowResponse> getStockMovements(StockMovementReportCriteria criteria);
}
