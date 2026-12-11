package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.returns.dto.RefundCommandResult;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.RefundResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnResponse;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.mapper.SalesReturnMapper;
import com.smartstock.backend.sales.returns.repository.RefundRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

@Service
public class SalesReturnServiceImpl implements SalesReturnService {
    private static final Set<String> RETURN_SORT_FIELDS = Set.of("returnedAt", "returnNumber");

    private final SalesReturnRepository salesReturnRepository;
    private final RefundRepository refundRepository;
    private final SaleRepository saleRepository;
    private final SalesReturnCommandWorker commandWorker;
    private final SalesReturnRequestHasher requestHasher;
    private final SalesReturnMapper salesReturnMapper;

    public SalesReturnServiceImpl(
        SalesReturnRepository salesReturnRepository,
        RefundRepository refundRepository,
        SaleRepository saleRepository,
        SalesReturnCommandWorker commandWorker,
        SalesReturnRequestHasher requestHasher,
        SalesReturnMapper salesReturnMapper
    ) {
        this.salesReturnRepository = salesReturnRepository;
        this.refundRepository = refundRepository;
        this.saleRepository = saleRepository;
        this.commandWorker = commandWorker;
        this.requestHasher = requestHasher;
        this.salesReturnMapper = salesReturnMapper;
    }

    @Override
    public SalesReturnCommandResult createReturn(Long saleId, SalesReturnCreateRequest request, String idempotencyKey) {
        validateSaleId(saleId);
        validateReturnShape(request);
        String key = requestHasher.normalizeKey(idempotencyKey);
        String hash = requestHasher.hashReturn(saleId, request);
        SalesReturnCommandResult replay = replayReturn(saleId, key, hash);
        if (replay != null) return replay;
        try {
            return commandWorker.createReturn(saleId, request, key, hash);
        } catch (DataIntegrityViolationException exception) {
            replay = replayReturn(saleId, key, hash);
            if (replay != null) return replay;
            throw exception;
        }
    }

    @Override
    public RefundCommandResult recordRefund(
        Long saleId, Long returnId, RefundCreateRequest request, String idempotencyKey
    ) {
        validateSaleId(saleId);
        validateId(returnId, "Return");
        if (request == null || request.paymentMethod() == null || request.amount() == null) {
            throw new InvalidRequestException("Payment method and refund amount are required.");
        }
        String key = requestHasher.normalizeKey(idempotencyKey);
        String hash = requestHasher.hashRefund(returnId, request);
        RefundCommandResult replay = replayRefund(saleId, returnId, key, hash);
        if (replay != null) return replay;
        try {
            return commandWorker.recordRefund(saleId, returnId, request, key, hash);
        } catch (DataIntegrityViolationException exception) {
            replay = replayRefund(saleId, returnId, key, hash);
            if (replay != null) return replay;
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SalesReturnResponse getReturn(Long saleId, Long returnId) {
        validateSaleId(saleId);
        validateId(returnId, "Return");
        SalesReturn salesReturn = salesReturnRepository.findDetailedByIdAndSaleId(returnId, saleId)
            .orElseThrow(() -> returnNotFound(returnId));
        return toResponse(salesReturn);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SalesReturnResponse> getReturns(Long saleId, int page, int size, String sort) {
        validateSaleId(saleId);
        validatePage(page, size);
        requireSaleExists(saleId);
        Pageable pageable = PageRequest.of(page, size, resolveSort(sort));
        Page<SalesReturnResponse> results = salesReturnRepository
            .findBySaleIdOrderByReturnedAtDescIdDesc(saleId, pageable)
            .map(this::toResponse);
        return PageResponse.from(results);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RefundResponse> getRefunds(Long saleId, Long returnId, int page, int size) {
        validateSaleId(saleId);
        validateId(returnId, "Return");
        validatePage(page, size);
        if (salesReturnRepository.findDetailedByIdAndSaleId(returnId, saleId).isEmpty()) {
            throw returnNotFound(returnId);
        }
        Page<RefundResponse> results = refundRepository
            .findBySalesReturnIdOrderByRefundedAtDescIdDesc(returnId, PageRequest.of(page, size))
            .map(salesReturnMapper::toResponse);
        return PageResponse.from(results);
    }

    private SalesReturnCommandResult replayReturn(Long saleId, String key, String hash) {
        SalesReturn previous = salesReturnRepository.findDetailedByIdempotencyKey(key).orElse(null);
        if (previous == null) return null;
        if (!saleId.equals(previous.getSale().getId()) || !hash.equals(previous.getRequestHash())) {
            throw new DuplicateResourceException(
                "IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different return."
            );
        }
        return new SalesReturnCommandResult(toResponse(previous), true);
    }

    private RefundCommandResult replayRefund(Long saleId, Long returnId, String key, String hash) {
        Refund previous = refundRepository.findDetailedByIdempotencyKey(key).orElse(null);
        if (previous == null) return null;
        if (!returnId.equals(previous.getSalesReturn().getId())
            || !saleId.equals(previous.getSalesReturn().getSale().getId())
            || !hash.equals(previous.getRequestHash())) {
            throw new DuplicateResourceException(
                "IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different refund."
            );
        }
        return new RefundCommandResult(salesReturnMapper.toResponse(previous), true);
    }

    private SalesReturnResponse toResponse(SalesReturn salesReturn) {
        return salesReturnMapper.toResponse(
            salesReturn, refundRepository.sumAmountBySalesReturnId(salesReturn.getId())
        );
    }

    private Sort resolveSort(String sort) {
        String value = sort == null || sort.isBlank() ? "returnedAt,desc" : sort.trim();
        String[] parts = value.split(",", -1);
        if (parts.length > 2 || !RETURN_SORT_FIELDS.contains(parts[0].trim())) {
            throw new InvalidRequestException("The requested return sort is invalid.");
        }
        Sort.Direction direction;
        try {
            direction = parts.length == 1 ? Sort.Direction.DESC : Sort.Direction.fromString(parts[1].trim());
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException("The requested return sort direction is invalid.");
        }
        return Sort.by(new Sort.Order(direction, parts[0].trim()), Sort.Order.desc("id"));
    }

    private void validateReturnShape(SalesReturnCreateRequest request) {
        if (request == null || request.reason() == null || request.reason().isBlank()
            || request.reason().trim().length() > 255 || request.items() == null
            || request.items().isEmpty() || request.items().size() > 100) {
            throw new InvalidRequestException("A return reason and between 1 and 100 return lines are required.");
        }
        Set<Long> itemIds = new HashSet<>();
        for (var item : request.items()) {
            if (item == null || item.saleItemId() == null || item.saleItemId() <= 0
                || item.quantity() == null || item.disposition() == null) {
                throw new InvalidRequestException("Each return line requires a sale item, quantity, and disposition.");
            }
            if (!itemIds.add(item.saleItemId())) {
                throw new InvalidRequestException("A sale item may appear only once in a return.");
            }
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Page must be non-negative and size must be between 1 and 100.");
        }
    }

    private void validateSaleId(Long saleId) {
        validateId(saleId, "Sale");
    }

    private void requireSaleExists(Long saleId) {
        if (!saleRepository.existsById(saleId)) {
            throw new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Sale with id '" + saleId + "' was not found.");
        }
    }

    private void validateId(Long id, String label) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(label + " id must be positive.");
        }
    }

    private ResourceNotFoundException returnNotFound(Long returnId) {
        return new ResourceNotFoundException(
            "RESOURCE_NOT_FOUND", "Sales return with id '" + returnId + "' was not found."
        );
    }
}