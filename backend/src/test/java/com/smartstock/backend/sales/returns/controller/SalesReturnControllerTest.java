package com.smartstock.backend.sales.returns.controller;

import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.returns.dto.RefundCommandResult;
import com.smartstock.backend.sales.returns.dto.RefundResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnResponse;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import com.smartstock.backend.sales.returns.entity.SalesReturnStatus;
import com.smartstock.backend.sales.returns.service.SalesReturnService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class SalesReturnControllerTest {
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000";

    @Mock private SalesReturnService salesReturnService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new SalesReturnController(salesReturnService)).build();
    }

    @Test
    void returnCreateUsesCreatedAndOkForReplay() throws Exception {
        when(salesReturnService.createReturn(eq(44L), any(), eq(KEY)))
            .thenReturn(new SalesReturnCommandResult(salesReturn(), false),
                new SalesReturnCommandResult(salesReturn(), true));
        String request = """
            {"reason":"damaged goods","items":[{"saleItemId":77,"quantity":1.2500,"disposition":"RESTOCK"}]}
            """;

        mockMvc.perform(post("/api/sales/44/returns")
                .header("Idempotency-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/sales/44/returns/91"));

        mockMvc.perform(post("/api/sales/44/returns")
                .header("Idempotency-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isOk());
    }

    @Test
    void invalidReturnQuantityIsRejectedBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/sales/44/returns")
                .header("Idempotency-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"reason":"damaged goods","items":[{"saleItemId":77,"quantity":0,"disposition":"RESTOCK"}]}
                    """))
            .andExpect(status().isBadRequest());

        verify(salesReturnService, never()).createReturn(any(), any(), any());
    }

    @Test
    void refundCreateReturnsCreatedAndLocation() throws Exception {
        RefundResponse response = new RefundResponse(
            101L, "RF-test", 91L, "RET-test", PaymentMethod.CASH, new BigDecimal("4.0000"),
            null, 41L, "cashier", Instant.parse("2026-12-11T10:00:00Z")
        );
        when(salesReturnService.recordRefund(eq(44L), eq(91L), any(), eq(KEY)))
            .thenReturn(new RefundCommandResult(response, false));

        mockMvc.perform(post("/api/sales/44/returns/91/refunds")
                .header("Idempotency-Key", KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"paymentMethod":"CASH","amount":4.0000}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/sales/44/returns/91/refunds/101"));
    }

    @Test
    void everyReturnEndpointDeclaresSalesAuthorization() {
        List<String> protectedMethods = List.of("createReturn", "getReturns", "getReturn", "recordRefund", "getRefunds");
        for (String methodName : protectedMethods) {
            PreAuthorize rule = Arrays.stream(SalesReturnController.class.getDeclaredMethods())
                .filter(method -> method.getName().equals(methodName))
                .map(method -> method.getAnnotation(PreAuthorize.class))
                .findFirst().orElseThrow();
            assertEquals("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')", rule.value());
        }
    }

    private SalesReturnResponse salesReturn() {
        return new SalesReturnResponse(
            91L, "RET-test", 44L, "INV-000044", SalesReturnStatus.COMPLETED, "damaged goods", 41L, "cashier",
            new BigDecimal("12.5000"), BigDecimal.ZERO.setScale(4), Instant.parse("2026-12-11T10:00:00Z"),
            List.of(new SalesReturnItemResponse(77L, 7L, "SKU-7", "Milk", new BigDecimal("5.0000"),
                BigDecimal.ZERO.setScale(4), new BigDecimal("1.2500"), ReturnDisposition.RESTOCK,
                new BigDecimal("12.5000")))
        );
    }
}