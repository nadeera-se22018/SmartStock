package com.smartstock.backend.reporting.dto.dashboard;

public record ActionableInsightResponse(
    String category,
    String severity,
    String title,
    String message,
    String metricLabel
) {
}
