package com.smartstock.backend.reporting.service;

import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class ReportingPeriodGenerator {

    public record PeriodBucket(String periodKey, LocalDate periodStart, LocalDate periodEnd) {
    }

    public List<PeriodBucket> generate(LocalDate from, LocalDate to, TrendGranularity granularity) {
        TrendGranularity resolved = granularity == null ? TrendGranularity.DAY : granularity;
        List<PeriodBucket> buckets = new ArrayList<>();
        switch (resolved) {
            case DAY -> {
                LocalDate cursor = from;
                while (!cursor.isAfter(to)) {
                    buckets.add(new PeriodBucket(dayKey(cursor), cursor, cursor));
                    cursor = cursor.plusDays(1);
                }
            }
            case WEEK -> {
                LocalDate cursor = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                while (!cursor.isAfter(to)) {
                    buckets.add(new PeriodBucket(weekKey(cursor), cursor, cursor.plusDays(6)));
                    cursor = cursor.plusWeeks(1);
                }
            }
            case MONTH -> {
                LocalDate cursor = from.withDayOfMonth(1);
                while (!cursor.isAfter(to)) {
                    LocalDate end = cursor.withDayOfMonth(cursor.lengthOfMonth());
                    buckets.add(new PeriodBucket(monthKey(cursor), cursor, end));
                    cursor = cursor.plusMonths(1);
                }
            }
        }
        return buckets;
    }

    public String bucketKeyFor(Instant instant, ZoneId zoneId, TrendGranularity granularity) {
        LocalDate localDate = instant.atZone(zoneId).toLocalDate();
        TrendGranularity resolved = granularity == null ? TrendGranularity.DAY : granularity;
        return switch (resolved) {
            case DAY -> dayKey(localDate);
            case WEEK -> weekKey(localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
            case MONTH -> monthKey(localDate);
        };
    }

    private String dayKey(LocalDate date) {
        return date.toString();
    }

    private String weekKey(LocalDate monday) {
        int weekYear = monday.get(IsoFields.WEEK_BASED_YEAR);
        int weekNumber = monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        return String.format(Locale.ROOT, "%04d-W%02d", weekYear, weekNumber);
    }

    private String monthKey(LocalDate date) {
        return YearMonth.from(date).toString();
    }
}
