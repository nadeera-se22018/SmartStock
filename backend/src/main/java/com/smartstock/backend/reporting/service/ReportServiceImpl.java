package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.report.GrossProfitPeriodRowResponse;
import com.smartstock.backend.reporting.dto.report.GrossProfitReportResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockCriteria;
import com.smartstock.backend.reporting.dto.report.InventoryStockReportResponse;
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
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.PurchasingReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository.TimeBucketGrossProfitMetrics;
import com.smartstock.backend.reporting.repository.StockMovementReportQueryRepository;
import com.smartstock.backend.reporting.service.ReportingPeriodGenerator.PeriodBucket;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    private final SalesReportQueryRepository salesReportQueryRepository;
    private final InventoryReportQueryRepository inventoryReportQueryRepository;
    private final PurchasingReportQueryRepository purchasingReportQueryRepository;
    private final StockMovementReportQueryRepository stockMovementReportQueryRepository;
    private final ReportingDateRangeResolver dateRangeResolver;
    private final ReportingPeriodGenerator periodGenerator;
    private final ReportingSupport reportingSupport;

    public ReportServiceImpl(
        SalesReportQueryRepository salesReportQueryRepository,
        InventoryReportQueryRepository inventoryReportQueryRepository,
        PurchasingReportQueryRepository purchasingReportQueryRepository,
        StockMovementReportQueryRepository stockMovementReportQueryRepository,
        ReportingDateRangeResolver dateRangeResolver,
        ReportingPeriodGenerator periodGenerator,
        ReportingSupport reportingSupport
    ) {
        this.salesReportQueryRepository = salesReportQueryRepository;
        this.inventoryReportQueryRepository = inventoryReportQueryRepository;
        this.purchasingReportQueryRepository = purchasingReportQueryRepository;
        this.stockMovementReportQueryRepository = stockMovementReportQueryRepository;
        this.dateRangeResolver = dateRangeResolver;
        this.periodGenerator = periodGenerator;
        this.reportingSupport = reportingSupport;
    }

    @Override
    public SalesSummaryReportResponse getSalesSummary(
        LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone
    ) {
        TrendGranularity granularity = groupBy == null ? TrendGranularity.DAY : groupBy;
        DateRangeCriteria range = dateRangeResolver.resolve(from, to, timezone);

        List<TimeBucketSalesMetrics> rawBuckets = salesReportQueryRepository.fetchHourlySalesSummary(
            range.startInstant(), range.endInstantExclusive()
        );
        List<PeriodBucket> periods = periodGenerator.generate(range.from(), range.to(), granularity);

        Map<String, SalesSummaryAccumulator> byPeriod = new HashMap<>();
        for (TimeBucketSalesMetrics bucket : rawBuckets) {
            String key = periodGenerator.bucketKeyFor(bucket.bucketInstant(), range.zoneId(), granularity);
            SalesSummaryAccumulator acc = byPeriod.computeIfAbsent(key, k -> new SalesSummaryAccumulator());
            acc.salesCount += bucket.salesCount();
            acc.grossSales = acc.grossSales.add(bucket.grossSales());
            acc.discountTotal = acc.discountTotal.add(bucket.discountTotal());
            acc.taxTotal = acc.taxTotal.add(bucket.taxTotal());
            acc.returnsCredited = acc.returnsCredited.add(bucket.returnsCredited());
            acc.amountCollected = acc.amountCollected.add(bucket.amountCollected());
            acc.refundsPaid = acc.refundsPaid.add(bucket.refundsPaid());
        }

        long totalSalesCount = 0L;
        BigDecimal totalGross = ReportingSupport.ZERO;
        BigDecimal totalDiscount = ReportingSupport.ZERO;
        BigDecimal totalTax = ReportingSupport.ZERO;
        BigDecimal totalReturns = ReportingSupport.ZERO;
        BigDecimal totalCollected = ReportingSupport.ZERO;
        BigDecimal totalRefunds = ReportingSupport.ZERO;

        List<SalesSummaryRowResponse> rows = new ArrayList<>(periods.size());
        for (PeriodBucket period : periods) {
            SalesSummaryAccumulator acc = byPeriod.get(period.periodKey());
            if (acc == null) {
                rows.add(new SalesSummaryRowResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    0L, ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO
                ));
            } else {
                BigDecimal gross = ReportingSupport.scale4(acc.grossSales);
                BigDecimal discount = ReportingSupport.scale4(acc.discountTotal);
                BigDecimal tax = ReportingSupport.scale4(acc.taxTotal);
                BigDecimal returns = ReportingSupport.scale4(acc.returnsCredited);
                BigDecimal netSales = ReportingSupport.scale4(gross.subtract(returns));
                BigDecimal collected = ReportingSupport.scale4(acc.amountCollected);
                BigDecimal refunds = ReportingSupport.scale4(acc.refundsPaid);
                BigDecimal netCollected = ReportingSupport.scale4(collected.subtract(refunds));

                totalSalesCount += acc.salesCount;
                totalGross = totalGross.add(gross);
                totalDiscount = totalDiscount.add(discount);
                totalTax = totalTax.add(tax);
                totalReturns = totalReturns.add(returns);
                totalCollected = totalCollected.add(collected);
                totalRefunds = totalRefunds.add(refunds);

                rows.add(new SalesSummaryRowResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    acc.salesCount, gross, discount, tax, returns, netSales,
                    collected, refunds, netCollected
                ));
            }
        }

        return new SalesSummaryReportResponse(
            reportingSupport.metadata(dateRangeResolver.now(), range),
            granularity,
            totalSalesCount,
            ReportingSupport.scale4(totalGross),
            ReportingSupport.scale4(totalDiscount),
            ReportingSupport.scale4(totalTax),
            ReportingSupport.scale4(totalReturns),
            ReportingSupport.scale4(totalGross.subtract(totalReturns)),
            ReportingSupport.scale4(totalCollected),
            ReportingSupport.scale4(totalRefunds),
            ReportingSupport.scale4(totalCollected.subtract(totalRefunds)),
            rows
        );
    }

    @Override
    public PageResponse<ProductSalesRowResponse> getProductSales(ProductSalesCriteria criteria) {
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.PRODUCT_SALES_SORTS, "netSales,desc"
        );
        long total = salesReportQueryRepository.countProductSales(range, criteria);
        List<ProductSalesRowResponse> rows = total == 0
            ? List.of()
            : salesReportQueryRepository.findProductSales(range, criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    @Override
    public InventoryStockReportResponse getInventoryStock(InventoryStockCriteria criteria) {
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.INVENTORY_STOCK_SORTS, "productName,asc"
        );
        InventoryStockSummaryResponse summary = inventoryReportQueryRepository.fetchInventoryStockSummary(criteria);
        long total = summary.totalSkus();
        List<InventoryStockRowResponse> rows = total == 0
            ? List.of()
            : inventoryReportQueryRepository.findInventoryStock(criteria, pageable);
        Instant now = dateRangeResolver.now();
        return new InventoryStockReportResponse(
            reportingSupport.pointInTimeMetadata(now, LocalDate.ofInstant(now, ZoneOffset.UTC), "UTC"),
            summary,
            reportingSupport.pageResponse(rows, pageable, total)
        );
    }

    @Override
    public PageResponse<LowStockProductRowResponse> getLowStockProducts(LowStockCriteria criteria) {
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.LOW_STOCK_SORTS, "shortfallQuantity,desc"
        );
        long total = inventoryReportQueryRepository.countLowStockProducts(criteria);
        List<LowStockProductRowResponse> rows = total == 0
            ? List.of()
            : inventoryReportQueryRepository.findLowStockProducts(criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    @Override
    public PageResponse<PurchaseHistoryRowResponse> getPurchaseHistory(PurchaseHistoryCriteria criteria) {
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), "UTC");
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.PURCHASE_HISTORY_SORTS, "orderDate,desc"
        );
        long total = purchasingReportQueryRepository.countPurchaseHistory(range.from(), range.to(), criteria);
        List<PurchaseHistoryRowResponse> rows = total == 0
            ? List.of()
            : purchasingReportQueryRepository.findPurchaseHistory(range.from(), range.to(), criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    @Override
    public PageResponse<SupplierTransactionRowResponse> getSupplierTransactions(SupplierTransactionCriteria criteria) {
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), "UTC");
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.SUPPLIER_TRANSACTION_SORTS, "totalOrderedAmount,desc"
        );
        long total = purchasingReportQueryRepository.countSupplierTransactions(range.from(), range.to(), criteria);
        List<SupplierTransactionRowResponse> rows = total == 0
            ? List.of()
            : purchasingReportQueryRepository.findSupplierTransactions(range.from(), range.to(), criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    @Override
    public PageResponse<SalesReturnReportRowResponse> getSalesReturns(SalesReturnReportCriteria criteria) {
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.SALES_RETURN_SORTS, "returnedAt,desc"
        );
        long total = salesReportQueryRepository.countSalesReturns(range, criteria);
        List<SalesReturnReportRowResponse> rows = total == 0
            ? List.of()
            : salesReportQueryRepository.findSalesReturns(range, criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    @Override
    public GrossProfitReportResponse getGrossProfitSummary(
        LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone, Long categoryId
    ) {
        TrendGranularity granularity = groupBy == null ? TrendGranularity.DAY : groupBy;
        DateRangeCriteria range = dateRangeResolver.resolve(from, to, timezone);

        List<TimeBucketGrossProfitMetrics> rawBuckets = salesReportQueryRepository.fetchHourlyGrossProfit(
            range.startInstant(), range.endInstantExclusive(), categoryId
        );
        List<PeriodBucket> periods = periodGenerator.generate(range.from(), range.to(), granularity);

        Map<String, ProfitAccumulator> byPeriod = new HashMap<>();
        for (TimeBucketGrossProfitMetrics bucket : rawBuckets) {
            String key = periodGenerator.bucketKeyFor(bucket.bucketInstant(), range.zoneId(), granularity);
            ProfitAccumulator acc = byPeriod.computeIfAbsent(key, k -> new ProfitAccumulator());
            acc.grossRevenueExTax = acc.grossRevenueExTax.add(bucket.grossRevenueExTax());
            acc.returnedRevenueExTax = acc.returnedRevenueExTax.add(bucket.returnedRevenueExTax());
            acc.grossCogs = acc.grossCogs.add(bucket.grossCogs());
            acc.restockedCogs = acc.restockedCogs.add(bucket.restockedCogs());
        }

        BigDecimal totalGrossRev = ReportingSupport.ZERO;
        BigDecimal totalReturnedRev = ReportingSupport.ZERO;
        BigDecimal totalGrossCogs = ReportingSupport.ZERO;
        BigDecimal totalRestockedCogs = ReportingSupport.ZERO;

        List<GrossProfitPeriodRowResponse> rows = new ArrayList<>(periods.size());
        for (PeriodBucket period : periods) {
            ProfitAccumulator acc = byPeriod.get(period.periodKey());
            if (acc == null) {
                rows.add(new GrossProfitPeriodRowResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO
                ));
            } else {
                BigDecimal grossRev = ReportingSupport.scale4(acc.grossRevenueExTax);
                BigDecimal retRev = ReportingSupport.scale4(acc.returnedRevenueExTax);
                BigDecimal netRev = ReportingSupport.scale4(grossRev.subtract(retRev));
                BigDecimal grossCogs = ReportingSupport.scale4(acc.grossCogs);
                BigDecimal restockedCogs = ReportingSupport.scale4(acc.restockedCogs);
                BigDecimal netCogs = ReportingSupport.scale4(grossCogs.subtract(restockedCogs));
                BigDecimal profit = ReportingSupport.scale4(netRev.subtract(netCogs));
                BigDecimal margin = ReportingSupport.grossMarginPercent(profit, netRev);

                totalGrossRev = totalGrossRev.add(grossRev);
                totalReturnedRev = totalReturnedRev.add(retRev);
                totalGrossCogs = totalGrossCogs.add(grossCogs);
                totalRestockedCogs = totalRestockedCogs.add(restockedCogs);

                rows.add(new GrossProfitPeriodRowResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    grossRev, retRev, netRev, grossCogs, restockedCogs, netCogs, profit, margin
                ));
            }
        }

        BigDecimal netRevTotal = ReportingSupport.scale4(totalGrossRev.subtract(totalReturnedRev));
        BigDecimal netCogsTotal = ReportingSupport.scale4(totalGrossCogs.subtract(totalRestockedCogs));
        BigDecimal grossProfitTotal = ReportingSupport.scale4(netRevTotal.subtract(netCogsTotal));
        BigDecimal marginTotal = ReportingSupport.grossMarginPercent(grossProfitTotal, netRevTotal);

        return new GrossProfitReportResponse(
            reportingSupport.metadata(dateRangeResolver.now(), range),
            granularity,
            categoryId,
            ReportingSupport.scale4(totalGrossRev),
            ReportingSupport.scale4(totalReturnedRev),
            netRevTotal,
            ReportingSupport.scale4(totalGrossCogs),
            ReportingSupport.scale4(totalRestockedCogs),
            netCogsTotal,
            grossProfitTotal,
            marginTotal,
            rows
        );
    }

    @Override
    public PageResponse<StockMovementReportRowResponse> getStockMovements(StockMovementReportCriteria criteria) {
        DateRangeCriteria range = dateRangeResolver.resolve(criteria.from(), criteria.to(), criteria.timezone());
        Pageable pageable = reportingSupport.resolvePageable(
            criteria.page(), criteria.size(), criteria.sort(),
            ReportingSupport.STOCK_MOVEMENT_SORTS, "createdAt,desc"
        );
        long total = stockMovementReportQueryRepository.countStockMovements(range, criteria);
        List<StockMovementReportRowResponse> rows = total == 0
            ? List.of()
            : stockMovementReportQueryRepository.findStockMovements(range, criteria, pageable);
        return reportingSupport.pageResponse(rows, pageable, total);
    }

    private static final class SalesSummaryAccumulator {
        long salesCount = 0L;
        BigDecimal grossSales = ReportingSupport.ZERO;
        BigDecimal discountTotal = ReportingSupport.ZERO;
        BigDecimal taxTotal = ReportingSupport.ZERO;
        BigDecimal returnsCredited = ReportingSupport.ZERO;
        BigDecimal amountCollected = ReportingSupport.ZERO;
        BigDecimal refundsPaid = ReportingSupport.ZERO;
    }

    private static final class ProfitAccumulator {
        BigDecimal grossRevenueExTax = ReportingSupport.ZERO;
        BigDecimal returnedRevenueExTax = ReportingSupport.ZERO;
        BigDecimal grossCogs = ReportingSupport.ZERO;
        BigDecimal restockedCogs = ReportingSupport.ZERO;
    }
}
