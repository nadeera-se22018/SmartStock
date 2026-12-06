package com.smartstock.backend.sales.service;

import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import com.smartstock.backend.sales.dto.PaymentCommandResult;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.PaymentResponse;
import com.smartstock.backend.sales.dto.SaleCommandResult;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.dto.SaleSearchCriteria;
import com.smartstock.backend.sales.entity.Payment;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.repository.PaymentRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.Set;

@Service
public class SaleServiceImpl implements SaleService {
    private static final Set<String> SEARCH_SORT_FIELDS = Set.of("saleDate", "invoiceNumber", "totalAmount", "createdAt");

    private final SaleRepository saleRepository;
    private final PaymentRepository paymentRepository;
    private final SaleCommandWorker commandWorker;
    private final SaleRequestHasher requestHasher;
    private final SaleMapper saleMapper;
    private final InvoiceRenderer invoiceRenderer;

    public SaleServiceImpl(
        SaleRepository saleRepository,
        PaymentRepository paymentRepository,
        SaleCommandWorker commandWorker,
        SaleRequestHasher requestHasher,
        SaleMapper saleMapper,
        InvoiceRenderer invoiceRenderer
    ) {
        this.saleRepository = saleRepository;
        this.paymentRepository = paymentRepository;
        this.commandWorker = commandWorker;
        this.requestHasher = requestHasher;
        this.saleMapper = saleMapper;
        this.invoiceRenderer = invoiceRenderer;
    }

    @Override
    public SaleCommandResult create(SaleCreateRequest request, String idempotencyKey) {
        validateSaleShape(request);
        String key = requestHasher.normalizeKey(idempotencyKey);
        String hash = requestHasher.hashSale(request);
        SaleCommandResult replay = replaySale(key, hash);
        if (replay != null) return replay;
        try {
            return new SaleCommandResult(commandWorker.create(request, key, hash), false);
        } catch (DataIntegrityViolationException exception) {
            if (!isKeyConflict(exception)) throw exception;
            replay = replaySale(key, hash);
            if (replay != null) return replay;
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SaleResponse getById(Long id) {
        return saleMapper.toResponse(findDetailedSale(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SaleResponse> search(SaleSearchCriteria criteria) {
        if (criteria == null) throw new InvalidRequestException("Sale search criteria are required.");
        validatePage(criteria.page(), criteria.size());
        validateId(criteria.customerId(), "Customer");
        validateId(criteria.cashierId(), "Cashier");
        if (criteria.from() != null && criteria.to() != null && criteria.from().isAfter(criteria.to())) {
            throw new InvalidRequestException("The from timestamp must not be after the to timestamp.");
        }
        Pageable pageable = PageRequest.of(criteria.page(), criteria.size(), resolveSort(criteria.sort()));
        Page<SaleResponse> page = saleRepository.search(
            criteria.customerId(), criteria.cashierId(), criteria.status(), criteria.paymentStatus(),
            criteria.from(), criteria.to(), pageable
        ).map(saleMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    public PaymentCommandResult recordPayment(Long saleId, PaymentCreateRequest request, String idempotencyKey) {
        validatePaymentShape(saleId, request);
        String key = requestHasher.normalizeKey(idempotencyKey);
        String hash = requestHasher.hashPayment(saleId, request);
        PaymentCommandResult replay = replayPayment(key, hash);
        if (replay != null) return replay;
        try {
            return new PaymentCommandResult(commandWorker.recordPayment(saleId, request, key, hash), false);
        } catch (DataIntegrityViolationException exception) {
            if (!isKeyConflict(exception)) throw exception;
            replay = replayPayment(key, hash);
            if (replay != null) return replay;
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long saleId) {
        return saleMapper.toInvoice(findDetailedSale(saleId));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderInvoicePdf(Long saleId) {
        return invoiceRenderer.render(saleMapper.toInvoice(findDetailedSale(saleId)));
    }

    private Sale findDetailedSale(Long id) {
        validateId(id, "Sale");
        return saleRepository.findDetailedById(id).orElseThrow(() ->
            new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Sale with id '" + id + "' was not found."));
    }

    private SaleCommandResult replaySale(String key, String hash) {
        Sale previous = saleRepository.findDetailedByIdempotencyKey(key).orElse(null);
        if (previous == null) return null;
        if (!hash.equals(previous.getRequestHash())) {
            throw new DuplicateResourceException("IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different sale.");
        }
        return new SaleCommandResult(saleMapper.toResponse(previous), true);
    }

    private PaymentCommandResult replayPayment(String key, String hash) {
        Payment previous = paymentRepository.findDetailedByIdempotencyKey(key).orElse(null);
        if (previous == null) return null;
        if (!hash.equals(previous.getRequestHash())) {
            throw new DuplicateResourceException("IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different payment.");
        }
        return new PaymentCommandResult(saleMapper.toPaymentResponse(previous), true);
    }

    private void validateSaleShape(SaleCreateRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new InvalidRequestException("A sale must contain at least one product line.");
        }
        if (request.items().stream().anyMatch(item -> item == null || item.productId() == null
            || item.quantity() == null)) {
            throw new InvalidRequestException("Each sale line must include a product and quantity.");
        }
        if (request.payments() != null && request.payments().stream().anyMatch(payment ->
            payment == null || payment.paymentMethod() == null || payment.amount() == null)) {
            throw new InvalidRequestException("Each initial payment must include a method and amount.");
        }
    }

    private void validatePaymentShape(Long saleId, PaymentCreateRequest request) {
        validateId(saleId, "Sale");
        if (request == null || request.paymentMethod() == null || request.amount() == null) {
            throw new InvalidRequestException("Payment method and amount are required.");
        }
    }

    private void validateId(Long id, String label) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(label + " id must be positive.");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Page must be non-negative and size must be between 1 and 100.");
        }
    }

    private Sort resolveSort(String sort) {
        String value = sort == null || sort.isBlank() ? "saleDate,desc" : sort.trim();
        String[] parts = value.split(",", -1);
        if (parts.length > 2 || !SEARCH_SORT_FIELDS.contains(parts[0].trim())) {
            throw new InvalidRequestException("The requested sale sort is invalid.");
        }
        Sort.Direction direction;
        try {
            direction = parts.length == 1 ? Sort.Direction.DESC : Sort.Direction.fromString(parts[1].trim());
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException("The requested sale sort direction is invalid.");
        }
        return Sort.by(new Sort.Order(direction, parts[0].trim()), Sort.Order.desc("id"));
    }

    private boolean isKeyConflict(DataIntegrityViolationException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().toLowerCase().contains("idempotency_key")) {
                return true;
            }
            if (cause instanceof SQLException sqlException) {
                for (SQLException current = sqlException; current != null; current = current.getNextException()) {
                    if (current.getMessage() != null && current.getMessage().toLowerCase().contains("idempotency_key")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}