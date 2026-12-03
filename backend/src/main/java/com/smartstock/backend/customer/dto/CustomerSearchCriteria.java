package com.smartstock.backend.customer.dto;

public record CustomerSearchCriteria(
    String search,
    Boolean active,
    int page,
    int size,
    String sort
) {
}