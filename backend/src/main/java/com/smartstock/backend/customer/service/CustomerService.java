package com.smartstock.backend.customer.service;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.customer.dto.CustomerCreateRequest;
import com.smartstock.backend.customer.dto.CustomerResponse;
import com.smartstock.backend.customer.dto.CustomerSaleSummaryResponse;
import com.smartstock.backend.customer.dto.CustomerSearchCriteria;
import com.smartstock.backend.customer.dto.CustomerUpdateRequest;

public interface CustomerService {
    CustomerResponse create(CustomerCreateRequest request);

    CustomerResponse getById(Long id);

    PageResponse<CustomerResponse> search(CustomerSearchCriteria criteria);

    CustomerResponse update(Long id, CustomerUpdateRequest request);

    void deactivate(Long id);

    PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    );
}