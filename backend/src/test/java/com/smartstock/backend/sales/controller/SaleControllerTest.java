package com.smartstock.backend.sales.controller;

import com.smartstock.backend.sales.dto.InvoiceBusinessResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import com.smartstock.backend.sales.dto.SaleCommandResult;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.service.SaleService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class SaleControllerTest {
    @Mock private SaleService saleService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new SaleController(saleService)).build();
    }

    @Test
    void createUsesCreatedForNewSaleAndOkForReplay() throws Exception {
        when(saleService.create(any(), eq("123e4567-e89b-12d3-a456-426614174000")))
            .thenReturn(new SaleCommandResult(saleResponse(), false), new SaleCommandResult(saleResponse(), true));
        String request = """
            {"items":[{"productId":7,"quantity":1.2500}]}
            """;

        mockMvc.perform(post("/api/sales")
                .header("Idempotency-Key", "123e4567-e89b-12d3-a456-426614174000")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/sales/44")));

        mockMvc.perform(post("/api/sales")
                .header("Idempotency-Key", "123e4567-e89b-12d3-a456-426614174000")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isOk());
    }

    @Test
    void createRejectsInvalidQuantityBeforeCallingService() throws Exception {
        mockMvc.perform(post("/api/sales")
                .header("Idempotency-Key", "123e4567-e89b-12d3-a456-426614174000")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"items":[{"productId":7,"quantity":0}]}
                    """))
            .andExpect(status().isBadRequest());

        verify(saleService, never()).create(any(), any());
    }

    @Test
    void invoicePdfReturnsDownloadablePdf() throws Exception {
        when(saleService.getInvoice(44L)).thenReturn(new InvoiceResponse(
            "INV-000044", Instant.parse("2026-12-06T10:00:00Z"), "USD",
            new InvoiceBusinessResponse("SmartStock", null, null, null), null,
            List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
            BigDecimal.ZERO, BigDecimal.ZERO, List.of()
        ));
        when(saleService.renderInvoicePdf(44L)).thenReturn("%PDF-test".getBytes());

        mockMvc.perform(get("/api/sales/44/invoice.pdf"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("INV-000044.pdf")));
    }

    @Test
    void salesEndpointsDeclareServerSideRoleRules() {
        List<String> protectedMethods = List.of("create", "search", "getById", "recordPayment", "getInvoice", "getInvoicePdf");
        for (String methodName : protectedMethods) {
            PreAuthorize rule = Arrays.stream(SaleController.class.getDeclaredMethods())
                .filter(method -> method.getName().equals(methodName))
                .map(method -> method.getAnnotation(PreAuthorize.class))
                .findFirst().orElseThrow();
            assertEquals("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')", rule.value());
        }
    }

    private SaleResponse saleResponse() {
        return new SaleResponse(44L, "INV-000044", SaleStatus.COMPLETED, PaymentStatus.UNPAID,
            Instant.parse("2026-12-06T10:00:00Z"), null, null, 41L, "Casey Cashier", "USD",
            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
            null, List.of(), List.of(), null, null);
    }
}