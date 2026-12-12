package com.smartstock.backend.reporting.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

final class ReportingSqlSupport {
    static final BigDecimal ZERO = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

    private ReportingSqlSupport() {
    }

    static BigDecimal scale4(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    static LocalDate toLocalDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }

    static String likePattern(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        String escaped = search.trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    static String buildOrderBy(Pageable pageable, Map<String, String> allowlist, String defaultOrder, String tieBreaker) {
        if (pageable == null || pageable.getSort().isUnsorted()) {
            return defaultOrder + ", " + tieBreaker;
        }
        Sort.Order order = pageable.getSort().iterator().next();
        String column = allowlist.get(order.getProperty());
        if (column == null) {
            return defaultOrder + ", " + tieBreaker;
        }
        String direction = order.isAscending() ? "ASC" : "DESC";
        return column + " " + direction + ", " + tieBreaker;
    }
}
