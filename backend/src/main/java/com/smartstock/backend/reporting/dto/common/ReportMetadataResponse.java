package com.smartstock.backend.reporting.dto.common;

import java.time.Instant;
import java.time.LocalDate;

public record ReportMetadataResponse(
    Instant generatedAt,
    LocalDate from,
    LocalDate to,
    String timezone,
    String currencyCode
) {
}
