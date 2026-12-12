package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.DashboardKpiResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.RecentTransactionResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendPointResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.GrossProfitTotals;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.LiveInventorySnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.OutstandingPurchaseOrderSnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.SalesAndReturnsSummary;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.reporting.service.ReportingPeriodGenerator.PeriodBucket;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {
    private static final int DEFAULT_RECENT_LIMIT = 10;
    private static final int MAX_RECENT_LIMIT = 25;

    private final DashboardQueryRepository dashboardQueryRepository;
    private final ReportingDateRangeResolver dateRangeResolver;
    private final ReportingPeriodGenerator periodGenerator;
    private final ReportingSupport reportingSupport;

    public DashboardServiceImpl(
        DashboardQueryRepository dashboardQueryRepository,
        ReportingDateRangeResolver dateRangeResolver,
        ReportingPeriodGenerator periodGenerator,
        ReportingSupport reportingSupport
    ) {
        this.dashboardQueryRepository = dashboardQueryRepository;
        this.dateRangeResolver = dateRangeResolver;
        this.periodGenerator = periodGenerator;
        this.reportingSupport = reportingSupport;
    }

    @Override
    public DashboardResponse getDashboard(LocalDate from, LocalDate to, String timezone, Integer recentLimit) {
        int resolvedLimit = resolveRecentLimit(recentLimit);
        DateRangeCriteria range = dateRangeResolver.resolve(from, to, timezone);

        SalesAndReturnsSummary salesSummary = dashboardQueryRepository.fetchSalesAndReturnsSummary(
            range.startInstant(), range.endInstantExclusive()
        );
        GrossProfitTotals profitTotals = dashboardQueryRepository.fetchGrossProfitTotals(
            range.startInstant(), range.endInstantExclusive(), null
        );
        LiveInventorySnapshot inventorySnapshot = dashboardQueryRepository.fetchLiveInventorySnapshot();
        OutstandingPurchaseOrderSnapshot poSnapshot = dashboardQueryRepository.fetchOutstandingPurchaseOrderSnapshot();
        List<RecentTransactionResponse> recentTransactions = dashboardQueryRepository.fetchRecentTransactions(resolvedLimit);

        BigDecimal totalGrossSales = ReportingSupport.scale4(salesSummary.totalGrossSales());
        BigDecimal totalReturnsCredited = ReportingSupport.scale4(salesSummary.totalReturnsCredited());
        BigDecimal totalNetSales = ReportingSupport.scale4(totalGrossSales.subtract(totalReturnsCredited));

        BigDecimal netRevenueExTax = ReportingSupport.scale4(
            profitTotals.grossRevenueExTax().subtract(profitTotals.returnedRevenueExTax())
        );
        BigDecimal netCogs = ReportingSupport.scale4(
            profitTotals.grossCogs().subtract(profitTotals.restockedCogs())
        );
        BigDecimal grossProfitEstimate = ReportingSupport.scale4(netRevenueExTax.subtract(netCogs));

        DashboardKpiResponse kpis = new DashboardKpiResponse(
            totalGrossSales,
            totalReturnsCredited,
            totalNetSales,
            salesSummary.completedSalesCount(),
            grossProfitEstimate,
            ReportingSupport.scale4(inventorySnapshot.inventoryValuation()),
            inventorySnapshot.lowStockCount(),
            inventorySnapshot.outOfStockCount(),
            poSnapshot.outstandingCount(),
            ReportingSupport.scale4(poSnapshot.outstandingValue())
        );

        return new DashboardResponse(
            reportingSupport.metadata(dateRangeResolver.now(), range),
            kpis,
            recentTransactions
        );
    }

    @Override
    public SalesTrendResponse getSalesTrends(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone) {
        TrendGranularity granularity = groupBy == null ? TrendGranularity.DAY : groupBy;
        DateRangeCriteria range = dateRangeResolver.resolve(from, to, timezone);

        List<TimeBucketSalesMetrics> rawBuckets = dashboardQueryRepository.fetchHourlySalesAndReturns(
            range.startInstant(), range.endInstantExclusive()
        );
        List<PeriodBucket> periods = periodGenerator.generate(range.from(), range.to(), granularity);

        Map<String, TrendAccumulator> byPeriod = new HashMap<>();
        for (TimeBucketSalesMetrics bucket : rawBuckets) {
            String key = periodGenerator.bucketKeyFor(bucket.bucketInstant(), range.zoneId(), granularity);
            TrendAccumulator acc = byPeriod.computeIfAbsent(key, k -> new TrendAccumulator());
            acc.salesCount += bucket.salesCount();
            acc.grossSales = acc.grossSales.add(bucket.grossSales());
            acc.discountTotal = acc.discountTotal.add(bucket.discountTotal());
            acc.taxTotal = acc.taxTotal.add(bucket.taxTotal());
            acc.returnsCredited = acc.returnsCredited.add(bucket.returnsCredited());
            acc.amountCollected = acc.amountCollected.add(bucket.amountCollected());
            acc.refundsPaid = acc.refundsPaid.add(bucket.refundsPaid());
        }

        List<SalesTrendPointResponse> points = new ArrayList<>(periods.size());
        for (PeriodBucket period : periods) {
            TrendAccumulator acc = byPeriod.get(period.periodKey());
            if (acc == null) {
                points.add(new SalesTrendPointResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    0L, ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO, ReportingSupport.ZERO,
                    ReportingSupport.ZERO, ReportingSupport.ZERO
                ));
            } else {
                BigDecimal gross = ReportingSupport.scale4(acc.grossSales);
                BigDecimal returns = ReportingSupport.scale4(acc.returnsCredited);
                BigDecimal collected = ReportingSupport.scale4(acc.amountCollected);
                BigDecimal refunds = ReportingSupport.scale4(acc.refundsPaid);
                points.add(new SalesTrendPointResponse(
                    period.periodKey(), period.periodStart(), period.periodEnd(),
                    acc.salesCount,
                    gross,
                    ReportingSupport.scale4(acc.discountTotal),
                    ReportingSupport.scale4(acc.taxTotal),
                    returns,
                    ReportingSupport.scale4(gross.subtract(returns)),
                    collected,
                    refunds,
                    ReportingSupport.scale4(collected.subtract(refunds))
                ));
            }
        }

        return new SalesTrendResponse(
            reportingSupport.metadata(dateRangeResolver.now(), range),
            granularity,
            points
        );
    }

    private int resolveRecentLimit(Integer recentLimit) {
        if (recentLimit == null) {
            return DEFAULT_RECENT_LIMIT;
        }
        if (recentLimit < 1 || recentLimit > MAX_RECENT_LIMIT) {
            throw new InvalidRequestException(
                "Query parameter 'recentLimit' must be between 1 and " + MAX_RECENT_LIMIT + "."
            );
        }
        return recentLimit;
    }

    private static final class TrendAccumulator {
        long salesCount = 0L;
        BigDecimal grossSales = ReportingSupport.ZERO;
        BigDecimal discountTotal = ReportingSupport.ZERO;
        BigDecimal taxTotal = ReportingSupport.ZERO;
        BigDecimal returnsCredited = ReportingSupport.ZERO;
        BigDecimal amountCollected = ReportingSupport.ZERO;
        BigDecimal refundsPaid = ReportingSupport.ZERO;
    }
}
