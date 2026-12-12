package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.sales.returns.entity.ReturnDisposition;

import java.time.LocalDate;

public record SalesReturnReportCriteria(
    LocalDate from,
    LocalDate to,
    String timezone,
    Long cashierId,
    ReturnDisposition disposition,
    String search,
    Integer page,
    Integer size,
    String sort
) {
}
