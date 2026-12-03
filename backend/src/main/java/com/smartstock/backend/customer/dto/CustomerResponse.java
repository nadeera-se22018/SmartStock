package com.smartstock.backend.customer.dto;

import java.time.Instant;

public record CustomerResponse(
    Long id,
    String name,
    String email,
    String phone,
    String address,
    boolean active,
    Long version,
    Instant createdAt,
    Instant updatedAt
) {
}