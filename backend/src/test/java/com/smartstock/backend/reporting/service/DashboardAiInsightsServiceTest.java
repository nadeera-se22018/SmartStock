package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.StockStatus;
import com.smartstock.backend.reporting.dto.dashboard.AiInsightsResponse;
import com.smartstock.backend.reporting.dto.dashboard.ReorderRecommendationResponse;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.GrossProfitTotals;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.LiveInventorySnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.SalesAndReturnsSummary;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardAiInsightsServiceTest {

    @Mock private DashboardQueryRepository dashboardQueryRepository;
    @Mock private SalesReportQueryRepository salesReportQueryRepository;
    @Mock private InventoryReportQueryRepository inventoryReportQueryRepository;
    @Mock private BusinessSettingsRepository businessSettingsRepository;

    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(clock, 366);
        ReportingPeriodGenerator generator = new ReportingPeriodGenerator();
        ReportingSupport support = new ReportingSupport(businessSettingsRepository);
        service = new DashboardServiceImpl(
            dashboardQueryRepository,
            resolver,
            generator,
            support,
            salesReportQueryRepository,
            inventoryReportQueryRepository
        );
    }

    @Test
    void rejectsOutOfRangeForecastDays() {
        assertThrows(InvalidRequestException.class,
            () -> service.getAiInsights(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 10), "UTC", 0));
        assertThrows(InvalidRequestException.class,
            () -> service.getAiInsights(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 10), "UTC", 31));
    }

    @Test
    void computesUpwardDemandProjectionReorderRecommendationsAndInsights() {
        when(businessSettingsRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        // 6-day window: first 3 days = $100/day, last 3 days = $200/day => +100% UP trend
        when(dashboardQueryRepository.fetchHourlySalesAndReturns(any(), any())).thenReturn(List.of(
            dayBucket("2026-06-01T12:00:00Z", 2L, "100.0000"),
            dayBucket("2026-06-02T12:00:00Z", 2L, "100.0000"),
            dayBucket("2026-06-03T12:00:00Z", 2L, "100.0000"),
            dayBucket("2026-06-04T12:00:00Z", 4L, "200.0000"),
            dayBucket("2026-06-05T12:00:00Z", 4L, "200.0000"),
            dayBucket("2026-06-06T12:00:00Z", 4L, "200.0000")
        ));
        when(dashboardQueryRepository.fetchSalesAndReturnsSummary(any(), any())).thenReturn(
            new SalesAndReturnsSummary(new BigDecimal("1000.0000"), new BigDecimal("120.0000"), 18L)
        );
        when(dashboardQueryRepository.fetchGrossProfitTotals(any(), any(), isNull())).thenReturn(
            new GrossProfitTotals(
                new BigDecimal("900.0000"),
                new BigDecimal("100.0000"),
                new BigDecimal("500.0000"),
                new BigDecimal("50.0000")
            )
        );
        when(dashboardQueryRepository.fetchLiveInventorySnapshot()).thenReturn(
            new LiveInventorySnapshot(new BigDecimal("12000.0000"), 2L, 1L)
        );
        when(inventoryReportQueryRepository.findLowStockProducts(any(), any())).thenReturn(List.of(
            new LowStockProductRowResponse(
                10L, "SKU-OOS", "Coffee Beans", "Beverages",
                new BigDecimal("0.0000"), new BigDecimal("0.0000"), new BigDecimal("10.0000"),
                new BigDecimal("10.0000"), StockStatus.OUT_OF_STOCK,
                new BigDecimal("8.0000"), new BigDecimal("80.0000")
            ),
            new LowStockProductRowResponse(
                11L, "SKU-FAST", "Whole Milk", "Dairy",
                new BigDecimal("4.0000"), new BigDecimal("4.0000"), new BigDecimal("10.0000"),
                new BigDecimal("6.0000"), StockStatus.LOW_STOCK,
                new BigDecimal("3.0000"), new BigDecimal("18.0000")
            )
        ));
        when(salesReportQueryRepository.findProductSales(any(), any(), any())).thenReturn(List.of(
            new ProductSalesRowResponse(
                11L, "SKU-FAST", "Whole Milk", "Dairy",
                new BigDecimal("12.0000"), BigDecimal.ZERO.setScale(4), new BigDecimal("12.0000"),
                new BigDecimal("60.0000"), BigDecimal.ZERO.setScale(4), new BigDecimal("60.0000"),
                BigDecimal.ZERO.setScale(4), new BigDecimal("60.0000"),
                new BigDecimal("36.0000"), new BigDecimal("24.0000")
            )
        ));

        AiInsightsResponse response = service.getAiInsights(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 6), "UTC", null
        );

        assertEquals(7, response.forecastDays());
        assertEquals("STATISTICAL_TREND_V1", response.model());
        assertEquals("UP", response.demandProjection().trendDirection());
        assertEquals("MEDIUM", response.demandProjection().confidenceLevel());
        assertEquals(6, response.demandProjection().activeSalesDays());
        assertTrue(response.demandProjection().projectedRevenue().compareTo(new BigDecimal("1000.0000")) > 0);
        assertTrue(response.demandProjection().projectedSalesCount() >= 20L);

        assertEquals(2, response.reorderRecommendations().size());
        ReorderRecommendationResponse first = response.reorderRecommendations().get(0);
        assertEquals("SKU-OOS", first.sku());
        assertEquals("CRITICAL", first.urgency());
        assertEquals(0, first.estimatedDaysUntilStockout());
        assertEquals(new BigDecimal("10.0000"), first.recommendedReorderQuantity());
        assertEquals(new BigDecimal("80.0000"), first.estimatedReorderCost());

        ReorderRecommendationResponse second = response.reorderRecommendations().get(1);
        assertEquals("SKU-FAST", second.sku());
        // 12 units / 6 days = 2 units/day; 4 on hand => 2 days until stockout => CRITICAL
        assertEquals(2, second.estimatedDaysUntilStockout());
        assertEquals("CRITICAL", second.urgency());
        // 2 units/day * 7 days = 14 target; 14 - 4 = 10 recommended qty => $30.0000 cost
        assertEquals(new BigDecimal("10.0000"), second.recommendedReorderQuantity());
        assertEquals(new BigDecimal("30.0000"), second.estimatedReorderCost());

        // Insights should cover INVENTORY (out of stock), RETURNS (12% elevated), MARGIN (43.75% strong), DEMAND (UP)
        assertTrue(response.insights().stream().anyMatch(i -> "INVENTORY".equals(i.category()) && "CRITICAL".equals(i.severity())));
        assertTrue(response.insights().stream().anyMatch(i -> "RETURNS".equals(i.category()) && "WARNING".equals(i.severity())));
        assertTrue(response.insights().stream().anyMatch(i -> "MARGIN".equals(i.category()) && "POSITIVE".equals(i.severity())));
        assertTrue(response.insights().stream().anyMatch(i -> "DEMAND".equals(i.category()) && "POSITIVE".equals(i.severity())));
    }

    private TimeBucketSalesMetrics dayBucket(String isoInstant, long salesCount, String netSales) {
        return new TimeBucketSalesMetrics(
            Instant.parse(isoInstant),
            salesCount,
            new BigDecimal(netSales),
            BigDecimal.ZERO.setScale(4),
            BigDecimal.ZERO.setScale(4),
            BigDecimal.ZERO.setScale(4),
            new BigDecimal(netSales),
            BigDecimal.ZERO.setScale(4)
        );
    }
}
