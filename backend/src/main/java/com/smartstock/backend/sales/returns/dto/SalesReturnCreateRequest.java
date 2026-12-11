package com.smartstock.backend.sales.returns.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SalesReturnCreateRequest(
    @NotBlank @Size(max = 255) String reason,
    @NotEmpty @Size(max = 100) List<@Valid SalesReturnItemRequest> items
) {
}