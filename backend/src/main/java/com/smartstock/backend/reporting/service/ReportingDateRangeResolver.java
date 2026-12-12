package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Component
public class ReportingDateRangeResolver {
    private static final int DEFAULT_WINDOW_DAYS = 30;
    private static final String DEFAULT_TIMEZONE = "UTC";

    private final Clock clock;
    private final int maxDateRangeDays;

    @Autowired
    public ReportingDateRangeResolver(
        @Value("${smartstock.reporting.max-date-range-days:366}") int maxDateRangeDays
    ) {
        this(Clock.systemUTC(), maxDateRangeDays);
    }

    public ReportingDateRangeResolver(Clock clock, int maxDateRangeDays) {
        this.clock = clock;
        this.maxDateRangeDays = maxDateRangeDays;
    }

    public DateRangeCriteria resolve(LocalDate from, LocalDate to, String timezone) {
        ZoneId zoneId = resolveZone(timezone);
        if ((from == null) != (to == null)) {
            throw new InvalidRequestException("Both 'from' and 'to' query parameters must be provided together.");
        }

        LocalDate resolvedFrom;
        LocalDate resolvedTo;
        if (from == null) {
            resolvedTo = LocalDate.now(clock.withZone(zoneId));
            resolvedFrom = resolvedTo.minusDays(DEFAULT_WINDOW_DAYS - 1L);
        } else {
            resolvedFrom = from;
            resolvedTo = to;
        }

        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new InvalidRequestException("'from' date must not be after 'to' date.");
        }

        long inclusiveDays = ChronoUnit.DAYS.between(resolvedFrom, resolvedTo) + 1L;
        if (inclusiveDays > maxDateRangeDays) {
            throw new InvalidRequestException(
                "Date range must not exceed " + maxDateRangeDays + " inclusive days."
            );
        }

        Instant startInstant = resolvedFrom.atStartOfDay(zoneId).toInstant();
        Instant endInstantExclusive = resolvedTo.plusDays(1).atStartOfDay(zoneId).toInstant();
        return new DateRangeCriteria(resolvedFrom, resolvedTo, zoneId, startInstant, endInstantExclusive);
    }

    public ZoneId resolveZone(String timezone) {
        String normalized = (timezone == null || timezone.isBlank()) ? DEFAULT_TIMEZONE : timezone.trim();
        try {
            return ZoneId.of(normalized);
        } catch (DateTimeException exception) {
            throw new InvalidRequestException("Invalid IANA timezone: " + normalized);
        }
    }

    public Instant now() {
        return clock.instant();
    }
}
