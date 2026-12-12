package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.report.GrossProfitReportResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.repository.InventoryReportQueryRepository;
import com.smartstock.backend.reporting.repository.PurchasingReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository;
import com.smartstock.backend.reporting.repository.SalesReportQueryRepository.TimeBucketGrossProfitMetrics;
import com.smartstock.backend.reporting.repository.StockMovementReportQueryRepository;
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
class ReportServiceTest {
    @Mock private SalesReportQueryRepository salesReportQueryRepository;
    @Mock private InventoryReportQueryRepository inventoryReportQueryRepository;
    @Mock private PurchasingReportQueryRepository purchasingReportQueryRepository;
    @Mock private StockMovementReportQueryRepository stockMovementReportQueryRepository;
    @Mock private BusinessSettingsRepository businessSettingsRepository;

    private ReportServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(clock, 366);
        ReportingPeriodGenerator generator = new ReportingPeriodGenerator();
        ReportingSupport support = new ReportingSupport(businessSettingsRepository);
        service = new ReportServiceImpl(
            salesReportQueryRepository,
            inventoryReportQueryRepository,
            purchasingReportQueryRepository,
            stockMovementReportQueryRepository,
            resolver,
            generator,
            support
        );
    }

    @Test
    void enforcesSortAllowlistAndPaginationBounds() {
        ProductSalesCriteria badSort = new ProductSalesCriteria(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), "UTC",
            null, null, null, 0, 20, "drop_table,desc"
        );
        assertThrows(InvalidRequestException.class, () -> service.getProductSales(badSort));

        ProductSalesCriteria badDirection = new ProductSalesCriteria(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), "UTC",
            null, null, null, 0, 20, "netSales,sideways"
        );
        assertThrows(InvalidRequestException.class, () -> service.getProductSales(badDirection));

        ProductSalesCriteria badPage = new ProductSalesCriteria(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), "UTC",
            null, null, null, -1, 20, null
        );
        assertThrows(InvalidRequestException.class, () -> service.getProductSales(badPage));

        ProductSalesCriteria badSize = new ProductSalesCriteria(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), "UTC",
            null, null, null, 0, 101, null
        );
        assertThrows(InvalidRequestException.class, () -> service.getProductSales(badSize));
    }

    @Test
    void grossProfitHandlesZeroNetRevenueAndNegativeProfitWhenNonRestockedReturnsExceedSales() {
        when(businessSettingsRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(salesReportQueryRepository.fetchHourlyGrossProfit(any(), any(), isNull())).thenReturn(List.of(
            // Day 1: zero net revenue (full return of 100, non-restocked COGS 60 -> profit -60, margin 0.0000)
            new TimeBucketGrossProfitMetrics(
                Instant.parse("2026-06-01T10:00:00Z"),
                new BigDecimal("100.0000"),
                new BigDecimal("100.0000"),
                new BigDecimal("60.0000"),
                new BigDecimal("0.0000")
            ),
            // Day 2: sales 200 ex-tax, COGS 120, return 50 with RESTOCK COGS 30 -> netRev 150, netCogs 90, profit 60, margin 40%
            new TimeBucketGrossProfitMetrics(
                Instant.parse("2026-06-02T10:00:00Z"),
                new BigDecimal("200.0000"),
                new BigDecimal("50.0000"),
                new BigDecimal("120.0000"),
                new BigDecimal("30.0000")
            )
        ));

        GrossProfitReportResponse report = service.getGrossProfitSummary(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), TrendGranularity.DAY, "UTC", null
        );

        assertEquals(2, report.periods().size());
        assertEquals(new BigDecimal("-60.0000"), report.periods().get(0).grossProfitEstimate());
        assertEquals(new BigDecimal("0.0000"), report.periods().get(0).grossMarginPercent());

        assertEquals(new BigDecimal("60.0000"), report.periods().get(1).grossProfitEstimate());
        assertEquals(new BigDecimal("40.0000"), report.periods().get(1).grossMarginPercent());

        // Overall: netRev = 150, netCogs = 150, grossProfit = 0.0000, margin = 0.0000
        assertEquals(new BigDecimal("150.0000"), report.netRevenueExTax());
        assertEquals(new BigDecimal("150.0000"), report.netCogs());
        assertEquals(new BigDecimal("0.0000"), report.grossProfitEstimate());
        assertEquals(new BigDecimal("0.0000"), report.grossMarginPercent());
    }

    @Test
    void grossProfitProducesNegativeTotalsWhenPriorPeriodReturnsExceedSalesAndZeroFillsEmptyDays() {
        when(businessSettingsRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(salesReportQueryRepository.fetchHourlyGrossProfit(any(), any(), org.mockito.ArgumentMatchers.eq(3L)))
            .thenReturn(List.of(
                new TimeBucketGrossProfitMetrics(
                    Instant.parse("2026-06-01T10:00:00Z"),
                    new BigDecimal("0.0000"),
                    new BigDecimal("300.0000"),
                    new BigDecimal("0.0000"),
                    new BigDecimal("0.0000")
                )
            ));

        GrossProfitReportResponse report = service.getGrossProfitSummary(
            LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), TrendGranularity.DAY, "UTC", 3L
        );

        assertEquals(3L, report.categoryId());
        assertEquals(2, report.periods().size());
        assertEquals(new BigDecimal("-300.0000"), report.periods().get(0).grossProfitEstimate());
        assertEquals(new BigDecimal("0.0000"), report.periods().get(1).grossProfitEstimate());
        assertEquals(new BigDecimal("-300.0000"), report.netRevenueExTax());
        assertEquals(new BigDecimal("-300.0000"), report.grossProfitEstimate());
    }
}
