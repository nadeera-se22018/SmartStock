package com.smartstock.backend.reporting.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.sales.entity.BusinessSettings;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class ReportingSupport {
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int DEFAULT_PAGE = 0;
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final String DEFAULT_CURRENCY = "USD";
    private static final String DEFAULT_BUSINESS_NAME = "SmartStock Business";

    public static final Set<String> PRODUCT_SALES_SORTS = Set.of(
        "netSales", "unitsSold", "grossProfitEstimate", "productName", "sku"
    );
    public static final Set<String> INVENTORY_STOCK_SORTS = Set.of(
        "productName", "sku", "quantityOnHand", "stockValuation"
    );
    public static final Set<String> LOW_STOCK_SORTS = Set.of(
        "shortfallQuantity", "quantityOnHand", "productName", "sku"
    );
    public static final Set<String> PURCHASE_HISTORY_SORTS = Set.of(
        "orderDate", "orderNumber", "totalAmount", "status"
    );
    public static final Set<String> SUPPLIER_TRANSACTION_SORTS = Set.of(
        "totalOrderedAmount", "outstandingAmount", "totalOrderCount", "supplierName"
    );
    public static final Set<String> SALES_RETURN_SORTS = Set.of(
        "returnedAt", "returnValueAmount", "returnNumber"
    );
    public static final Set<String> STOCK_MOVEMENT_SORTS = Set.of(
        "createdAt", "quantity", "movementType"
    );

    private final BusinessSettingsRepository businessSettingsRepository;

    public ReportingSupport(BusinessSettingsRepository businessSettingsRepository) {
        this.businessSettingsRepository = businessSettingsRepository;
    }

    public String currencyCode() {
        return businessSettingsRepository.findFirstByOrderByIdAsc()
            .map(BusinessSettings::getCurrencyCode)
            .filter(code -> code != null && !code.isBlank())
            .orElse(DEFAULT_CURRENCY);
    }

    public String businessName() {
        return businessSettingsRepository.findFirstByOrderByIdAsc()
            .map(BusinessSettings::getBusinessName)
            .filter(name -> name != null && !name.isBlank())
            .orElse(DEFAULT_BUSINESS_NAME);
    }

    public ReportMetadataResponse metadata(Instant generatedAt, DateRangeCriteria range) {
        return new ReportMetadataResponse(
            generatedAt, range.from(), range.to(), range.zoneId().getId(), currencyCode()
        );
    }

    public ReportMetadataResponse pointInTimeMetadata(Instant generatedAt, LocalDate asOfDate, String timezone) {
        return new ReportMetadataResponse(
            generatedAt, asOfDate, asOfDate, timezone, currencyCode()
        );
    }

    public Pageable resolvePageable(
        Integer page, Integer size, String sort, Set<String> allowedSortFields, String defaultSort
    ) {
        int resolvedPage = page == null ? DEFAULT_PAGE : page;
        int resolvedSize = size == null ? DEFAULT_SIZE : size;
        if (resolvedPage < 0) {
            throw new InvalidRequestException("Query parameter 'page' must be greater than or equal to 0.");
        }
        if (resolvedSize < 1 || resolvedSize > MAX_SIZE) {
            throw new InvalidRequestException("Query parameter 'size' must be between 1 and " + MAX_SIZE + ".");
        }
        return PageRequest.of(resolvedPage, resolvedSize, parseSort(sort, allowedSortFields, defaultSort));
    }

    public Sort parseSort(String sort, Set<String> allowedSortFields, String defaultSort) {
        String raw = (sort == null || sort.isBlank()) ? defaultSort : sort.trim();
        String[] parts = raw.split(",", -1);
        if (parts.length > 2) {
            throw new InvalidRequestException("Invalid sort parameter: " + raw);
        }
        String field = parts[0].trim();
        if (!allowedSortFields.contains(field)) {
            throw new InvalidRequestException("Unsupported sort field: " + field);
        }
        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            String dir = parts[1].trim().toLowerCase(Locale.ROOT);
            if ("asc".equals(dir)) {
                direction = Sort.Direction.ASC;
            } else if ("desc".equals(dir)) {
                direction = Sort.Direction.DESC;
            } else {
                throw new InvalidRequestException("Invalid sort direction: " + parts[1].trim());
            }
        }
        return Sort.by(direction, field);
    }

    public <T> PageResponse<T> pageResponse(List<T> content, Pageable pageable, long totalElements) {
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / pageable.getPageSize());
        return new PageResponse<>(content, pageable.getPageNumber(), pageable.getPageSize(), totalElements, totalPages);
    }

    public static BigDecimal scale4(BigDecimal value) {
        return value == null ? ZERO : value.setScale(4, RoundingMode.HALF_UP);
    }

    public static BigDecimal grossMarginPercent(BigDecimal grossProfitEstimate, BigDecimal netRevenueExTax) {
        if (netRevenueExTax == null || netRevenueExTax.compareTo(BigDecimal.ZERO) == 0) {
            return ZERO;
        }
        return grossProfitEstimate
            .multiply(HUNDRED)
            .divide(netRevenueExTax, 4, RoundingMode.HALF_UP);
    }
}
