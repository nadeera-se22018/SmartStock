package com.smartstock.backend.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaleCreateRequest(
    Long customerId,
    @NotEmpty @Size(max = 100) List<@Valid SaleItemRequest> items,
    @Size(max = 2000) String notes,
    @Size(max = 20) List<@Valid PaymentCreateRequest> payments
) {
}