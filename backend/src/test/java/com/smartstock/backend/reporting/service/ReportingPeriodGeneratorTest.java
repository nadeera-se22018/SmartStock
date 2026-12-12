package com.smartstock.backend.reporting.service;

import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.service.ReportingPeriodGenerator.PeriodBucket;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReportingPeriodGeneratorTest {
    private final ReportingPeriodGenerator generator = new ReportingPeriodGenerator();

    @Test
    void generatesChronologicalDailyBuckets() {
        List<PeriodBucket> buckets = generator.generate(
            LocalDate.of(2026, 1, 30), LocalDate.of(2026, 2, 1), TrendGranularity.DAY
        );

        assertEquals(3, buckets.size());
        assertEquals(new PeriodBucket("2026-01-30", LocalDate.of(2026, 1, 30), LocalDate.of(2026, 1, 30)), buckets.get(0));
        assertEquals(new PeriodBucket("2026-01-31", LocalDate.of(2026, 1, 31), LocalDate.of(2026, 1, 31)), buckets.get(1));
        assertEquals(new PeriodBucket("2026-02-01", LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 1)), buckets.get(2));
    }

    @Test
    void generatesIsoMondayToSundayWeeklyBucketsAcrossYearBoundary() {
        // 2025-12-31 is Wednesday of ISO week 2026-W01 (Mon 2025-12-29 .. Sun 2026-01-04)
        List<PeriodBucket> buckets = generator.generate(
            LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 6), TrendGranularity.WEEK
        );

        assertEquals(2, buckets.size());
        assertEquals(new PeriodBucket("2026-W01", LocalDate.of(2025, 12, 29), LocalDate.of(2026, 1, 4)), buckets.get(0));
        assertEquals(new PeriodBucket("2026-W02", LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 11)), buckets.get(1));
    }

    @Test
    void generatesMonthlyBucketsIncludingLeapYearFebruary() {
        List<PeriodBucket> buckets = generator.generate(
            LocalDate.of(2024, 1, 15), LocalDate.of(2024, 3, 2), TrendGranularity.MONTH
        );

        assertEquals(3, buckets.size());
        assertEquals(new PeriodBucket("2024-01", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31)), buckets.get(0));
        assertEquals(new PeriodBucket("2024-02", LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29)), buckets.get(1));
        assertEquals(new PeriodBucket("2024-03", LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 31)), buckets.get(2));
    }

    @Test
    void mapsLateNightUtcInstantIntoNextLocalDayInPositiveOffsetTimezone() {
        Instant lateUtc = Instant.parse("2026-06-15T20:00:00Z");

        assertEquals("2026-06-15", generator.bucketKeyFor(lateUtc, ZoneId.of("UTC"), TrendGranularity.DAY));
        assertEquals("2026-06-16", generator.bucketKeyFor(lateUtc, ZoneId.of("Asia/Colombo"), TrendGranularity.DAY));
        assertEquals("2026-06", generator.bucketKeyFor(lateUtc, ZoneId.of("Asia/Colombo"), TrendGranularity.MONTH));
    }
}
