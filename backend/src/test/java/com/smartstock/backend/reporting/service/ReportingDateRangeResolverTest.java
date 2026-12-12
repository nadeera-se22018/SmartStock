package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReportingDateRangeResolverTest {

    @Test
    void defaultsToLastThirtyInclusiveCalendarDaysInRequestedTimezone() {
        Clock fixed = Clock.fixed(Instant.parse("2026-06-15T20:00:00Z"), ZoneOffset.UTC);
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(fixed, 366);

        // 2026-06-15T20:00:00Z is 2026-06-15 in UTC and 2026-06-16 01:30 in Asia/Colombo (+05:30)
        DateRangeCriteria utcRange = resolver.resolve(null, null, null);
        assertEquals(ZoneId.of("UTC"), utcRange.zoneId());
        assertEquals(LocalDate.of(2026, 5, 17), utcRange.from());
        assertEquals(LocalDate.of(2026, 6, 15), utcRange.to());
        assertEquals(Instant.parse("2026-05-17T00:00:00Z"), utcRange.startInstant());
        assertEquals(Instant.parse("2026-06-16T00:00:00Z"), utcRange.endInstantExclusive());

        DateRangeCriteria range = resolver.resolve(null, null, "Asia/Colombo");

        assertEquals(LocalDate.of(2026, 5, 18), range.from());
        assertEquals(LocalDate.of(2026, 6, 16), range.to());
        assertEquals(ZoneId.of("Asia/Colombo"), range.zoneId());
        assertEquals(Instant.parse("2026-05-17T18:30:00Z"), range.startInstant());
        assertEquals(Instant.parse("2026-06-16T18:30:00Z"), range.endInstantExclusive());
    }

    @Test
    void rejectsHalfSpecifiedDateRange() {
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(Clock.systemUTC(), 366);

        assertThrows(InvalidRequestException.class,
            () -> resolver.resolve(LocalDate.of(2026, 1, 1), null, "UTC"));
        assertThrows(InvalidRequestException.class,
            () -> resolver.resolve(null, LocalDate.of(2026, 1, 31), "UTC"));
    }

    @Test
    void rejectsInvertedDateRange() {
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(Clock.systemUTC(), 366);

        assertThrows(InvalidRequestException.class,
            () -> resolver.resolve(LocalDate.of(2026, 2, 10), LocalDate.of(2026, 2, 1), "UTC"));
    }

    @Test
    void rejectsRangeExceedingMaxDaysAndAcceptsExactBoundary() {
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(Clock.systemUTC(), 366);

        DateRangeCriteria exact = resolver.resolve(
            LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), "UTC"
        );
        assertEquals(LocalDate.of(2026, 1, 1), exact.from());
        assertEquals(LocalDate.of(2027, 1, 1), exact.to());

        assertThrows(InvalidRequestException.class,
            () -> resolver.resolve(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 2), "UTC"));
    }

    @Test
    void rejectsInvalidTimezone() {
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(Clock.systemUTC(), 366);

        assertThrows(InvalidRequestException.class,
            () -> resolver.resolve(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), "Not/A_Zone"));
    }

    @Test
    void handlesDstSpringForwardAndFallBackBoundaries() {
        ReportingDateRangeResolver resolver = new ReportingDateRangeResolver(Clock.systemUTC(), 366);

        // America/New_York springs forward on 2026-03-08 (23-hour day)
        DateRangeCriteria springForward = resolver.resolve(
            LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 8), "America/New_York"
        );
        assertEquals(Instant.parse("2026-03-08T05:00:00Z"), springForward.startInstant());
        assertEquals(Instant.parse("2026-03-09T04:00:00Z"), springForward.endInstantExclusive());
        assertEquals(Duration.ofHours(23),
            Duration.between(springForward.startInstant(), springForward.endInstantExclusive()));

        // America/New_York falls back on 2026-11-01 (25-hour day)
        DateRangeCriteria fallBack = resolver.resolve(
            LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 1), "America/New_York"
        );
        assertEquals(Instant.parse("2026-11-01T04:00:00Z"), fallBack.startInstant());
        assertEquals(Instant.parse("2026-11-02T05:00:00Z"), fallBack.endInstantExclusive());
        assertEquals(Duration.ofHours(25),
            Duration.between(fallBack.startInstant(), fallBack.endInstantExclusive()));
    }
}
