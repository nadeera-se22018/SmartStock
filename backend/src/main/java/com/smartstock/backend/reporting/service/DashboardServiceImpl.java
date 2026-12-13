package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.ActionableInsightResponse;
import com.smartstock.backend.reporting.dto.dashboard.AiInsightsResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardKpiResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.DemandProjectionResponse;
import com.smartstock.backend.reporting.dto.dashboard.RecentTransactionResponse;
import com.smartstock.backend.reporting.dto.dashboard.ReorderRecommendationResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendPointResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.GrossProfitTotals;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.LiveInventorySnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.OutstandingPurchaseOrderSnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.SalesAndReturnsSummary;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.reporting.service.ReportingPeriodGenerator.PeriodBucket;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {
    private static final int DEFAULT_RECENT_LIMIT = 10;
    private static final int MAX_RECENT_LIMIT = 25;
    private static final int DEFAULT_FORECAST_DAYS = 7;
    private static final int MAX_FORECAST_DAYS = 30;
    private static final int MAX_REORDER_RECOMMENDATIONS = 8;
    private static final String AI_MODEL_NAME = "STATISTICAL_TREND_V1";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TREND_THRESHOLD_PCT = new BigDecimal("5.00");
    private static final BigDecimal RECENT_WEIGHT = new BigDecimal("0.65");
    private static final BigDecimal BASELINE_WEIGHT = new BigDecimal("0.35");

    private final DashboardQueryRepository dashboardQueryRepository;
    private final ReportingDateRangeResolver dateRangeResolver;
    private final ReportingPeriodGenerator periodGenerator;
    private final ReportingSupport reportingSupport;
    private final SalesReportQueryRepository salesReportQueryRepository;
    private final InventoryReportQueryRepository inventoryReportQueryRepository;

    public DashboardServiceImpl(
        DashboardQueryRepository dashboardQueryRepository,
        ReportingDateRangeResolver dateRangeResolver,
        ReportingPeriodGenerator periodGenerator,
        ReportingSupport reportingSupport
    ) {
        this(dashboardQueryRepository, dateRangeResolver, periodGenerator, reportingSupport, null, null);
    }

    @Autowired
    public DashboardServiceImpl(
        DashboardQueryRepository dashboardQueryRepository,
        ReportingDateRangeResolver dateRangeResolver,
        ReportingPeriodGenerator periodGenerator,
        ReportingSupport reportingSupport,
        SalesReportQueryRepository salesReportQueryRepository,
        InventoryReportQueryRepository inventoryReportQueryRepository
    ) {
        this.dashboardQueryRepository = dashboardQueryRepository;
        this.dateRangeResolver = dateRangeResolver;
        this.periodGenerator = periodGenerator;
        this.reportingSupport = reportingSupport;
        this.salesReportQueryRepository = salesReportQueryRepository;
        this.inventoryReportQueryRepository = inventoryReportQueryRepository;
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

    @Override
    public AiInsightsResponse getAiInsights(LocalDate from, LocalDate to, String timezone, Integer forecastDays) {
        int resolvedForecastDays = resolveForecastDays(forecastDays);
        DateRangeCriteria range = dateRangeResolver.resolve(from, to, timezone);

        List<SalesTrendPointResponse> dailyPoints = buildTrendPoints(range, TrendGranularity.DAY);
        SalesAndReturnsSummary salesSummary = dashboardQueryRepository.fetchSalesAndReturnsSummary(
            range.startInstant(), range.endInstantExclusive()
        );
        GrossProfitTotals profitTotals = dashboardQueryRepository.fetchGrossProfitTotals(
            range.startInstant(), range.endInstantExclusive(), null
        );
        LiveInventorySnapshot inventorySnapshot = dashboardQueryRepository.fetchLiveInventorySnapshot();

        List<LowStockProductRowResponse> lowStockRows = inventoryReportQueryRepository == null
            ? List.of()
            : inventoryReportQueryRepository.findLowStockProducts(
                new LowStockCriteria(null, null, false, 0, 20, "shortfallQuantity,desc"),
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "shortfallQuantity"))
            );
        List<ProductSalesRowResponse> productSalesRows = salesReportQueryRepository == null
            ? List.of()
            : salesReportQueryRepository.findProductSales(
                range,
                new ProductSalesCriteria(
                    range.from(), range.to(), range.zoneId().getId(),
                    null, null, null, 0, 50, "unitsSold,desc"
                ),
                PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "unitsSold"))
            );

        DemandProjectionResponse demandProjection = computeDemandProjection(dailyPoints, resolvedForecastDays);
        List<ReorderRecommendationResponse> recommendations = computeReorderRecommendations(
            lowStockRows, productSalesRows, dailyPoints.size(), resolvedForecastDays
        );
        List<ActionableInsightResponse> insights = computeActionableInsights(
            salesSummary, profitTotals, inventorySnapshot, demandProjection
        );

        return new AiInsightsResponse(
            reportingSupport.metadata(dateRangeResolver.now(), range),
            resolvedForecastDays,
            AI_MODEL_NAME,
            demandProjection,
            recommendations,
            insights
        );
    }

    private List<SalesTrendPointResponse> buildTrendPoints(DateRangeCriteria range, TrendGranularity granularity) {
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
        return points;
    }

    private DemandProjectionResponse computeDemandProjection(
        List<SalesTrendPointResponse> dailyPoints,
        int forecastDays
    ) {
        int observedDays = Math.max(1, dailyPoints.size());
        BigDecimal totalNetRevenue = ReportingSupport.ZERO;
        long totalSalesCount = 0L;
        int activeSalesDays = 0;

        for (SalesTrendPointResponse point : dailyPoints) {
            BigDecimal net = point.netSales() == null ? ReportingSupport.ZERO : point.netSales();
            totalNetRevenue = totalNetRevenue.add(net);
            totalSalesCount += point.salesCount();
            if (point.salesCount() > 0 || net.signum() > 0) {
                activeSalesDays++;
            }
        }

        BigDecimal daysDecimal = BigDecimal.valueOf(observedDays);
        BigDecimal avgDailyRevenue = totalNetRevenue.divide(daysDecimal, 4, RoundingMode.HALF_UP);
        double avgDailySales = (double) totalSalesCount / observedDays;

        BigDecimal trendChangePercent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal blendedDailyRevenue = avgDailyRevenue;
        double blendedDailySales = avgDailySales;

        if (dailyPoints.size() >= 4) {
            int splitIndex = dailyPoints.size() / 2;
            BigDecimal firstHalfRev = ReportingSupport.ZERO;
            BigDecimal secondHalfRev = ReportingSupport.ZERO;
            long secondHalfSales = 0L;
            for (int i = 0; i < dailyPoints.size(); i++) {
                BigDecimal net = dailyPoints.get(i).netSales() == null
                    ? ReportingSupport.ZERO : dailyPoints.get(i).netSales();
                if (i < splitIndex) {
                    firstHalfRev = firstHalfRev.add(net);
                } else {
                    secondHalfRev = secondHalfRev.add(net);
                    secondHalfSales += dailyPoints.get(i).salesCount();
                }
            }
            int firstCount = splitIndex;
            int secondCount = dailyPoints.size() - splitIndex;
            BigDecimal firstAvg = firstHalfRev.divide(BigDecimal.valueOf(firstCount), 4, RoundingMode.HALF_UP);
            BigDecimal secondAvg = secondHalfRev.divide(BigDecimal.valueOf(secondCount), 4, RoundingMode.HALF_UP);
            double secondSalesAvg = (double) secondHalfSales / secondCount;

            if (firstAvg.signum() > 0) {
                trendChangePercent = secondAvg.subtract(firstAvg)
                    .multiply(HUNDRED)
                    .divide(firstAvg, 2, RoundingMode.HALF_UP);
            } else if (secondAvg.signum() > 0) {
                trendChangePercent = HUNDRED.setScale(2, RoundingMode.HALF_UP);
            }

            blendedDailyRevenue = secondAvg.multiply(RECENT_WEIGHT)
                .add(avgDailyRevenue.multiply(BASELINE_WEIGHT))
                .setScale(4, RoundingMode.HALF_UP);
            blendedDailySales = (secondSalesAvg * 0.65) + (avgDailySales * 0.35);
        }

        if (blendedDailyRevenue.signum() < 0) {
            blendedDailyRevenue = ReportingSupport.ZERO;
        }
        if (blendedDailySales < 0) {
            blendedDailySales = 0.0;
        }

        String trendDirection;
        if (trendChangePercent.compareTo(TREND_THRESHOLD_PCT) > 0) {
            trendDirection = "UP";
        } else if (trendChangePercent.compareTo(TREND_THRESHOLD_PCT.negate()) < 0) {
            trendDirection = "DOWN";
        } else {
            trendDirection = "STABLE";
        }

        String confidenceLevel;
        if (activeSalesDays >= 14) {
            confidenceLevel = "HIGH";
        } else if (activeSalesDays >= 5) {
            confidenceLevel = "MEDIUM";
        } else {
            confidenceLevel = "LOW";
        }

        BigDecimal projectedRevenue = ReportingSupport.scale4(
            blendedDailyRevenue.multiply(BigDecimal.valueOf(forecastDays))
        );
        long projectedSalesCount = Math.max(0L, Math.round(blendedDailySales * forecastDays));

        return new DemandProjectionResponse(
            projectedRevenue,
            projectedSalesCount,
            ReportingSupport.scale4(avgDailyRevenue.max(ReportingSupport.ZERO)),
            trendChangePercent,
            trendDirection,
            confidenceLevel,
            activeSalesDays,
            observedDays
        );
    }

    private List<ReorderRecommendationResponse> computeReorderRecommendations(
        List<LowStockProductRowResponse> lowStockRows,
        List<ProductSalesRowResponse> productSalesRows,
        int observedDays,
        int forecastDays
    ) {
        if (lowStockRows.isEmpty()) {
            return List.of();
        }
        int safeDays = Math.max(1, observedDays);
        Map<Long, ProductSalesRowResponse> salesByProduct = new HashMap<>();
        for (ProductSalesRowResponse row : productSalesRows) {
            salesByProduct.put(row.productId(), row);
        }

        List<ReorderRecommendationResponse> recommendations = new ArrayList<>();
        for (LowStockProductRowResponse low : lowStockRows) {
            ProductSalesRowResponse salesRow = salesByProduct.get(low.productId());
            BigDecimal netUnits = salesRow == null || salesRow.netUnitsSold() == null
                ? ReportingSupport.ZERO
                : salesRow.netUnitsSold().max(ReportingSupport.ZERO);
            BigDecimal avgDailyUnits = netUnits.divide(BigDecimal.valueOf(safeDays), 4, RoundingMode.HALF_UP);
            BigDecimal onHand = low.quantityOnHand() == null ? ReportingSupport.ZERO : low.quantityOnHand();
            BigDecimal reorderLevel = low.reorderLevel() == null ? ReportingSupport.ZERO : low.reorderLevel();
            BigDecimal shortfall = low.shortfallQuantity() == null ? ReportingSupport.ZERO : low.shortfallQuantity();
            BigDecimal costPrice = low.costPrice() == null ? ReportingSupport.ZERO : low.costPrice();

            Integer daysUntilStockout;
            if (onHand.signum() <= 0) {
                daysUntilStockout = 0;
            } else if (avgDailyUnits.signum() > 0) {
                daysUntilStockout = onHand.divide(avgDailyUnits, 0, RoundingMode.FLOOR).intValue();
            } else {
                daysUntilStockout = null;
            }

            BigDecimal projectedDemand = avgDailyUnits.multiply(BigDecimal.valueOf(forecastDays));
            BigDecimal targetStock = reorderLevel.max(projectedDemand);
            BigDecimal rawRecommended = targetStock.subtract(onHand).max(shortfall);
            if (rawRecommended.signum() <= 0 && onHand.signum() <= 0) {
                rawRecommended = BigDecimal.ONE;
            }
            BigDecimal recommendedQty = rawRecommended.setScale(0, RoundingMode.CEILING).setScale(4, RoundingMode.HALF_UP);
            BigDecimal estimatedCost = ReportingSupport.scale4(recommendedQty.multiply(costPrice));

            String urgency;
            String reason;
            if (onHand.signum() <= 0) {
                urgency = "CRITICAL";
                reason = "Currently out of stock; immediate replenishment recommended.";
            } else if (daysUntilStockout != null && daysUntilStockout <= 3) {
                urgency = "CRITICAL";
                reason = "Projected to stock out within " + daysUntilStockout + " day(s) at current sales velocity.";
            } else if ((daysUntilStockout != null && daysUntilStockout <= 7) || shortfall.signum() > 0) {
                urgency = "HIGH";
                reason = daysUntilStockout != null
                    ? "Below reorder threshold with ~" + daysUntilStockout + " days of stock remaining."
                    : "On-hand quantity is below configured reorder threshold.";
            } else {
                urgency = "MEDIUM";
                reason = "At reorder threshold; schedule replenishment for upcoming " + forecastDays + "-day demand.";
            }

            recommendations.add(new ReorderRecommendationResponse(
                low.productId(),
                low.sku(),
                low.productName(),
                low.categoryName(),
                ReportingSupport.scale4(onHand),
                ReportingSupport.scale4(reorderLevel),
                avgDailyUnits,
                daysUntilStockout,
                recommendedQty,
                estimatedCost,
                urgency,
                reason
            ));
        }

        recommendations.sort(Comparator
            .comparingInt((ReorderRecommendationResponse r) -> urgencyRank(r.urgency()))
            .thenComparing(
                ReorderRecommendationResponse::estimatedDaysUntilStockout,
                Comparator.nullsLast(Comparator.naturalOrder())
            )
            .thenComparing(ReorderRecommendationResponse::estimatedReorderCost, Comparator.reverseOrder())
        );

        return recommendations.size() > MAX_REORDER_RECOMMENDATIONS
            ? recommendations.subList(0, MAX_REORDER_RECOMMENDATIONS)
            : recommendations;
    }

    private List<ActionableInsightResponse> computeActionableInsights(
        SalesAndReturnsSummary salesSummary,
        GrossProfitTotals profitTotals,
        LiveInventorySnapshot inventorySnapshot,
        DemandProjectionResponse demandProjection
    ) {
        List<ActionableInsightResponse> insights = new ArrayList<>();

        if (inventorySnapshot.outOfStockCount() > 0) {
            insights.add(new ActionableInsightResponse(
                "INVENTORY",
                "CRITICAL",
                "Out-of-stock SKUs impacting revenue",
                inventorySnapshot.outOfStockCount() + " active product(s) are out of stock and "
                    + inventorySnapshot.lowStockCount() + " are at or below reorder levels.",
                inventorySnapshot.outOfStockCount() + " out of stock"
            ));
        } else if (inventorySnapshot.lowStockCount() > 0) {
            insights.add(new ActionableInsightResponse(
                "INVENTORY",
                "WARNING",
                "Low-stock products need replenishment",
                inventorySnapshot.lowStockCount() + " active product(s) are currently at or below their reorder level.",
                inventorySnapshot.lowStockCount() + " low stock"
            ));
        } else {
            insights.add(new ActionableInsightResponse(
                "INVENTORY",
                "POSITIVE",
                "Inventory levels are healthy",
                "All active products are currently above their configured reorder thresholds.",
                "0 stock alerts"
            ));
        }

        BigDecimal grossSales = ReportingSupport.scale4(salesSummary.totalGrossSales());
        BigDecimal returnsCredited = ReportingSupport.scale4(salesSummary.totalReturnsCredited());
        if (grossSales.signum() > 0) {
            BigDecimal returnRate = returnsCredited.multiply(HUNDRED)
                .divide(grossSales, 2, RoundingMode.HALF_UP);
            if (returnRate.compareTo(new BigDecimal("10.00")) >= 0) {
                insights.add(new ActionableInsightResponse(
                    "RETURNS",
                    "WARNING",
                    "Elevated return rate detected",
                    "Returns represent " + returnRate + "% of gross sales in this period. Review top returned SKUs and quality notes.",
                    returnRate + "% return rate"
                ));
            } else if (returnRate.signum() > 0) {
                insights.add(new ActionableInsightResponse(
                    "RETURNS",
                    "INFO",
                    "Return volume within normal range",
                    "Returns account for " + returnRate + "% of gross sales over the selected window.",
                    returnRate + "% return rate"
                ));
            }
        }

        BigDecimal netRevExTax = ReportingSupport.scale4(
            profitTotals.grossRevenueExTax().subtract(profitTotals.returnedRevenueExTax())
        );
        BigDecimal netCogs = ReportingSupport.scale4(
            profitTotals.grossCogs().subtract(profitTotals.restockedCogs())
        );
        BigDecimal grossProfit = ReportingSupport.scale4(netRevExTax.subtract(netCogs));
        if (netRevExTax.signum() > 0) {
            BigDecimal marginPct = grossProfit.multiply(HUNDRED)
                .divide(netRevExTax, 2, RoundingMode.HALF_UP);
            if (marginPct.compareTo(new BigDecimal("15.00")) < 0) {
                insights.add(new ActionableInsightResponse(
                    "MARGIN",
                    "WARNING",
                    "Gross margin is compressed",
                    "Estimated gross margin is " + marginPct + "%. Review discounting and supplier unit costs.",
                    marginPct + "% margin"
                ));
            } else if (marginPct.compareTo(new BigDecimal("30.00")) >= 0) {
                insights.add(new ActionableInsightResponse(
                    "MARGIN",
                    "POSITIVE",
                    "Strong gross margin performance",
                    "Estimated gross margin reached " + marginPct + "% across net sales in this period.",
                    marginPct + "% margin"
                ));
            } else {
                insights.add(new ActionableInsightResponse(
                    "MARGIN",
                    "INFO",
                    "Steady gross margin",
                    "Estimated gross margin is " + marginPct + "% for the selected date range.",
                    marginPct + "% margin"
                ));
            }
        }

        if (demandProjection.activeSalesDays() == 0) {
            insights.add(new ActionableInsightResponse(
                "DEMAND",
                "INFO",
                "Limited historical sales signal",
                "No completed sales were recorded in the selected range. Widen the date window for stronger demand forecasts.",
                "0 active days"
            ));
        } else if ("UP".equals(demandProjection.trendDirection())) {
            insights.add(new ActionableInsightResponse(
                "DEMAND",
                "POSITIVE",
                "Upward sales momentum",
                "Recent daily net revenue is trending up by " + demandProjection.trendChangePercent()
                    + "% compared to the earlier half of the window.",
                "+" + demandProjection.trendChangePercent() + "% trend"
            ));
        } else if ("DOWN".equals(demandProjection.trendDirection())) {
            insights.add(new ActionableInsightResponse(
                "DEMAND",
                "WARNING",
                "Downward sales trend",
                "Recent daily net revenue declined by " + demandProjection.trendChangePercent().abs()
                    + "% compared to the earlier half of the window.",
                demandProjection.trendChangePercent() + "% trend"
            ));
        }

        return insights;
    }

    private int urgencyRank(String urgency) {
        return switch (urgency) {
            case "CRITICAL" -> 0;
            case "HIGH" -> 1;
            default -> 2;
        };
    }

    private int resolveForecastDays(Integer forecastDays) {
        if (forecastDays == null) {
            return DEFAULT_FORECAST_DAYS;
        }
        if (forecastDays < 1 || forecastDays > MAX_FORECAST_DAYS) {
            throw new InvalidRequestException(
                "Query parameter 'forecastDays' must be between 1 and " + MAX_FORECAST_DAYS + "."
            );
        }
        return forecastDays;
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
