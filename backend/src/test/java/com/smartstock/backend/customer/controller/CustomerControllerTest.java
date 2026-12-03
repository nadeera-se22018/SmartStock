package com.smartstock.backend.customer.controller;

import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.GlobalExceptionHandler;
import com.smartstock.backend.customer.dto.CustomerCreateRequest;
import com.smartstock.backend.customer.dto.CustomerResponse;
import com.smartstock.backend.customer.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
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
class CustomerControllerTest {
    @Mock
    private CustomerService customerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new CustomerController(customerService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @Test
    void createReturnsCreatedAndCustomerLocation() throws Exception {
        when(customerService.create(any())).thenReturn(customerResponse(7L));

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Taylor Morgan",
                      "email": "taylor@example.com",
                      "phone": "+1 (212) 555-0123"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/api/customers/7")));
    }

    @Test
    void createAcceptsBlankOptionalEmailAndIgnoresServerManagedFields() throws Exception {
        when(customerService.create(any())).thenReturn(customerResponse(7L));

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Taylor Morgan",
                      "email": "   ",
                      "active": false,
                      "version": 99,
                      "normalizedEmail": "attacker@example.com",
                      "normalizedPhone": "9999999999"
                    }
                    """))
            .andExpect(status().isCreated());

        verify(customerService).create(new CustomerCreateRequest(
            "Taylor Morgan", "   ", null, null
        ));
    }

    @Test
    void createRejectsInvalidEmailAndMissingName() throws Exception {
        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Taylor Morgan","email":"not-an-email"}
                    """))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"   "}
                    """))
            .andExpect(status().isBadRequest());

        verify(customerService, never()).create(any());
    }

    @Test
    void unavailableSalesHistoryReturnsStandardNotImplementedError() throws Exception {
        when(customerService.getSalesHistory(7L, 0, 20, "saleDate,desc"))
            .thenThrow(new FeatureNotImplementedException("Sales history is not available."));

        mockMvc.perform(get("/api/customers/7/sales-history"))
            .andExpect(status().isNotImplemented())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("\"code\":\"NOT_IMPLEMENTED\"")));
    }

    @Test
    void allCustomerOperationsRequireAdminOrSalesStaff() throws Exception {
        List<String> protectedMethods = List.of(
            "create", "getById", "search", "update", "deactivate", "salesHistory"
        );
        for (String methodName : protectedMethods) {
            PreAuthorize preAuthorize = java.util.Arrays.stream(CustomerController.class.getDeclaredMethods())
                .filter(method -> method.getName().equals(methodName))
                .map(method -> method.getAnnotation(PreAuthorize.class))
                .findFirst()
                .orElseThrow();
            assertEquals("hasAnyRole('ADMIN', 'SALES_STAFF')", preAuthorize.value());
        }
    }

    private CustomerResponse customerResponse(Long id) {
        return new CustomerResponse(id, "Taylor Morgan", "taylor@example.com", null, null,
            true, 0L, null, null);
    }
}