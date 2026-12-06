package com.smartstock.backend.sales.adapter;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.customer.dto.CustomerSaleSummaryResponse;
import com.smartstock.backend.customer.port.CustomerSalesHistoryReader;
import com.smartstock.backend.sales.repository.SalesHistoryRepository;
import com.smartstock.backend.sales.repository.SalesHistoryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Component
public class SalesCustomerHistoryAdapter implements CustomerSalesHistoryReader {
    private static final Set<String> SORT_FIELDS = Set.of("saleDate", "invoiceNumber", "totalAmount");
    private final SalesHistoryRepository historyRepository;

    public SalesCustomerHistoryAdapter(SalesHistoryRepository historyRepository) {
        this.historyRepository = historyRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    ) {
        if (customerId == null || customerId <= 0 || page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Customer id, page, or size is invalid.");
        }
        Pageable pageable = PageRequest.of(page, size, resolveSort(sort));
        Page<CustomerSaleSummaryResponse> result = historyRepository.findCustomerHistory(customerId, pageable)
            .map(this::toResponse);
        return PageResponse.from(result);
    }

    private CustomerSaleSummaryResponse toResponse(SalesHistoryProjection projection) {
        return new CustomerSaleSummaryResponse(
            projection.getSaleId(), projection.getInvoiceNumber(), projection.getSaleDate(),
            projection.getStatus().name(), projection.getTotalAmount()
        );
    }

    private Sort resolveSort(String sort) {
        String value = sort == null || sort.isBlank() ? "saleDate,desc" : sort.trim();
        String[] parts = value.split(",", -1);
        if (parts.length > 2 || !SORT_FIELDS.contains(parts[0].trim())) {
            throw new InvalidRequestException("The requested customer sales-history sort is invalid.");
        }
        Sort.Direction direction;
        try {
            direction = parts.length == 1 ? Sort.Direction.DESC : Sort.Direction.fromString(parts[1].trim());
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException("The requested customer sales-history sort direction is invalid.");
        }
        return Sort.by(new Sort.Order(direction, parts[0].trim()), Sort.Order.desc("id"));
    }
}