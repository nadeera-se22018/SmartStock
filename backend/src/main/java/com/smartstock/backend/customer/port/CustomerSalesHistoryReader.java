package com.smartstock.backend.customer.port;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.customer.dto.CustomerSaleSummaryResponse;

public interface CustomerSalesHistoryReader {
    PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    );
}