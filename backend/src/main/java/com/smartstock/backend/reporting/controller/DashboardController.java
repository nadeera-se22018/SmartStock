package com.smartstock.backend.reporting.controller;

import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.AiInsightsResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;
import com.smartstock.backend.reporting.service.DashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<DashboardResponse> getDashboard(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Integer recentLimit
    ) {
        return ResponseEntity.ok(dashboardService.getDashboard(from, to, timezone, recentLimit));
    }

    @GetMapping("/sales-trends")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<SalesTrendResponse> getSalesTrends(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) TrendGranularity groupBy,
        @RequestParam(required = false) String timezone
    ) {
        return ResponseEntity.ok(dashboardService.getSalesTrends(from, to, groupBy, timezone));
    }

    @GetMapping("/ai-insights")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<AiInsightsResponse> getAiInsights(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) String timezone,
        @RequestParam(required = false) Integer forecastDays
    ) {
        return ResponseEntity.ok(dashboardService.getAiInsights(from, to, timezone, forecastDays));
    }
}
