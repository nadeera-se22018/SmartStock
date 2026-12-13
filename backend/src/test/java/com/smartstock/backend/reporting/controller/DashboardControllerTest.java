package com.smartstock.backend.reporting.controller;

import com.smartstock.backend.common.exception.GlobalExceptionHandler;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.AiInsightsResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardKpiResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.DemandProjectionResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;
import com.smartstock.backend.reporting.service.DashboardService;
import com.smartstock.backend.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
    controllers = DashboardController.class,
    excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class)
)
@Import({GlobalExceptionHandler.class, DashboardControllerTest.TestSecurityConfig.class})
class DashboardControllerTest {

    @EnableMethodSecurity
    static class TestSecurityConfig {
        @Bean
        SecurityFilterChain testFilterChain(HttpSecurity http) throws Exception {
            return http
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .build();
        }
    }

    @Autowired private MockMvc mockMvc;
    @MockitoBean private DashboardService dashboardService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/sales-trends"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/ai-insights"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanViewDashboardAndTrends() throws Exception {
        when(dashboardService.getDashboard(any(), any(), any(), any())).thenReturn(sampleDashboard());
        when(dashboardService.getSalesTrends(any(), any(), any(), any())).thenReturn(sampleTrend());

        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.metadata.currencyCode").value("USD"))
            .andExpect(jsonPath("$.kpis.completedSalesCount").value(5));

        mockMvc.perform(get("/api/dashboard/sales-trends").param("groupBy", "WEEK"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.groupBy").value("WEEK"));

        when(dashboardService.getAiInsights(any(), any(), any(), any())).thenReturn(sampleAiInsights());
        mockMvc.perform(get("/api/dashboard/ai-insights").param("forecastDays", "14"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.forecastDays").value(14))
            .andExpect(jsonPath("$.demandProjection.trendDirection").value("UP"));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void managerCanViewDashboard() throws Exception {
        when(dashboardService.getDashboard(any(), any(), any(), any())).thenReturn(sampleDashboard());
        when(dashboardService.getSalesTrends(any(), any(), any(), any())).thenReturn(sampleTrend());

        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/sales-trends"))
            .andExpect(status().isOk());

        when(dashboardService.getAiInsights(any(), any(), any(), any())).thenReturn(sampleAiInsights());
        mockMvc.perform(get("/api/dashboard/ai-insights"))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "INVENTORY_STAFF")
    void inventoryStaffDeniedOnDashboardAndTrends() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/dashboard/sales-trends"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/dashboard/ai-insights"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @WithMockUser(roles = "SALES_STAFF")
    void salesStaffDeniedOnDashboardAndTrends() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/dashboard/sales-trends"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/dashboard/ai-insights"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void invalidRequestReturns400WithValidationFailedCode() throws Exception {
        when(dashboardService.getDashboard(any(), any(), any(), any()))
            .thenThrow(new InvalidRequestException("Both 'from' and 'to' query parameters must be provided together."));

        mockMvc.perform(get("/api/dashboard").param("from", "2026-06-01"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private DashboardResponse sampleDashboard() {
        return new DashboardResponse(
            new ReportMetadataResponse(
                Instant.parse("2026-06-15T10:00:00Z"),
                LocalDate.of(2026, 5, 17), LocalDate.of(2026, 6, 15), "UTC", "USD"
            ),
            new DashboardKpiResponse(
                new BigDecimal("500.0000"), BigDecimal.ZERO.setScale(4), new BigDecimal("500.0000"),
                5L, new BigDecimal("180.0000"), new BigDecimal("1000.0000"),
                2L, 1L, 1L, new BigDecimal("300.0000")
            ),
            List.of()
        );
    }

    private SalesTrendResponse sampleTrend() {
        return new SalesTrendResponse(
            new ReportMetadataResponse(
                Instant.parse("2026-06-15T10:00:00Z"),
                LocalDate.of(2026, 5, 17), LocalDate.of(2026, 6, 15), "UTC", "USD"
            ),
            TrendGranularity.WEEK,
            List.of()
        );
    }

    private AiInsightsResponse sampleAiInsights() {
        return new AiInsightsResponse(
            new ReportMetadataResponse(
                Instant.parse("2026-06-15T10:00:00Z"),
                LocalDate.of(2026, 5, 17), LocalDate.of(2026, 6, 15), "UTC", "USD"
            ),
            14,
            "STATISTICAL_TREND_V1",
            new DemandProjectionResponse(
                new BigDecimal("1400.0000"), 14L, new BigDecimal("100.0000"),
                new BigDecimal("12.50"), "UP", "MEDIUM", 10, 30
            ),
            List.of(),
            List.of()
        );
    }
}
