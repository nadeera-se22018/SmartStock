package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.GrossProfitTotals;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.LiveInventorySnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.OutstandingPurchaseOrderSnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.SalesAndReturnsSummary;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.sales.entity.BusinessSettings;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    @Mock private DashboardQueryRepository dashboardQueryRepository;
    @Mock private BusinessSettingsRepository businessSettingsRepository;

    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(clock, 366);
        ReportingPeriodGenerator generator = new ReportingPeriodGenerator();
        ReportingSupport support = new ReportingSupport(businessSettingsRepository);
        service = new DashboardServiceImpl(dashboardQueryRepository, resolver, generator, support);
    }

    @Test
    void computesDashboardKpisIncludingNetSalesAndGrossProfitEstimate() {
        when(businessSettingsRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(
            new BusinessSettings("Acme Store", "LKR", BigDecimal.ZERO, "INV", 1L)
        ));
        when(dashboardQueryRepository.fetchSalesAndReturnsSummary(any(), any())).thenReturn(
            new SalesAndReturnsSummary(new BigDecimal("1000.0000"), new BigDecimal("150.0000"), 12L)
        );
        when(dashboardQueryRepository.fetchGrossProfitTotals(any(), any(), isNull())).thenReturn(
            new GrossProfitTotals(
                new BigDecimal("900.0000"),
                new BigDecimal("135.0000"),
                new BigDecimal("500.0000"),
                new BigDecimal("50.0000")
            )
        );
        when(dashboardQueryRepository.fetchLiveInventorySnapshot()).thenReturn(
            new LiveInventorySnapshot(new BigDecimal("25000.5000"), 4L, 2L)
        );
        when(dashboardQueryRepository.fetchOutstandingPurchaseOrderSnapshot()).thenReturn(
            new OutstandingPurchaseOrderSnapshot(3L, new BigDecimal("4200.0000"))
        );
        when(dashboardQueryRepository.fetchRecentTransactions(10)).thenReturn(List.of());

        DashboardResponse response = service.getDashboard(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 15), "UTC", null
        );

        assertEquals("LKR", response.metadata().currencyCode());
        assertEquals(new BigDecimal("850.0000"), response.kpis().totalNetSales());
        // netRev = 900 - 135 = 765; netCogs = 500 - 50 = 450; grossProfit = 315
        assertEquals(new BigDecimal("315.0000"), response.kpis().grossProfitEstimate());
        assertEquals(12L, response.kpis().completedSalesCount());
        assertEquals(4L, response.kpis().lowStockCount());
        assertEquals(2L, response.kpis().outOfStockCount());
        assertEquals(3L, response.kpis().outstandingPurchaseOrdersCount());
    }

    @Test
    void rejectsOutOfBoundsRecentLimit() {
        assertThrows(InvalidRequestException.class,
            () -> service.getDashboard(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), "UTC", 0));
        assertThrows(InvalidRequestException.class,
            () -> service.getDashboard(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), "UTC", 26));
    }

    @Test
    void zeroFillsEmptyTrendPeriodsAndRollsUpInRequestedTimezone() {
        when(businessSettingsRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        // 2026-06-01T20:00:00Z is 2026-06-02 01:30 in Asia/Colombo (+05:30)
        when(dashboardQueryRepository.fetchHourlySalesAndReturns(any(), any())).thenReturn(List.of(
            new TimeBucketSalesMetrics(
                Instant.parse("2026-06-01T20:00:00Z"),
                2L,
                new BigDecimal("200.0000"),
                new BigDecimal("10.0000"),
                new BigDecimal("15.0000"),
                new BigDecimal("25.0000"),
                new BigDecimal("180.0000"),
                new BigDecimal("20.0000")
            )
        ));

        SalesTrendResponse trend = service.getSalesTrends(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 3), TrendGranularity.DAY, "Asia/Colombo"
        );

        assertEquals(3, trend.points().size());
        assertEquals("2026-06-01", trend.points().get(0).periodKey());
        assertEquals(new BigDecimal("0.0000"), trend.points().get(0).netSales());
        assertEquals("2026-06-02", trend.points().get(1).periodKey());
        assertEquals(new BigDecimal("175.0000"), trend.points().get(1).netSales());
        assertEquals(new BigDecimal("160.0000"), trend.points().get(1).netCollected());
        assertEquals("2026-06-03", trend.points().get(2).periodKey());
        assertEquals(new BigDecimal("0.0000"), trend.points().get(2).grossSales());
    }
}
