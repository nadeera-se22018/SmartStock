package com.smartstock.backend.reporting.dto.report;

import java.time.LocalDate;

public record SupplierTransactionCriteria(
    LocalDate from,
    LocalDate to,
    Long supplierId,
    Boolean active,
    Integer page,
    Integer size,
    String sort
) {
}
