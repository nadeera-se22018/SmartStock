package com.smartstock.backend.reporting.dto.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public record DateRangeCriteria(
    LocalDate from,
    LocalDate to,
    ZoneId zoneId,
    Instant startInstant,
    Instant endInstantExclusive
) {
}
