package com.smartstock.backend.reporting.dto.report;

import java.time.LocalDate;

public record ProductSalesCriteria(
    LocalDate from,
    LocalDate to,
    String timezone,
    Long categoryId,
    Long productId,
    String search,
    Integer page,
    Integer size,
    String sort
) {
}
