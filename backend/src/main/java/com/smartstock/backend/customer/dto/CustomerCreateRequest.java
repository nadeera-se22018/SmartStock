package com.smartstock.backend.customer.dto;

import com.smartstock.backend.customer.validation.OptionalEmail;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerCreateRequest(
    @NotBlank @Size(max = 180) String name,
    @OptionalEmail @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @Size(max = 500) String address
) {
}