package com.smartstock.backend.reporting.dto.dashboard;

import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;

import java.util.List;

public record AiInsightsResponse(
    ReportMetadataResponse metadata,
    int forecastDays,
    String model,
    DemandProjectionResponse demandProjection,
    List<ReorderRecommendationResponse> reorderRecommendations,
    List<ActionableInsightResponse> insights
) {
}
