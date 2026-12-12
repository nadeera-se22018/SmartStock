package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.audit.AuditLogWriter;
import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.PostCommitEventPublisher;
import com.smartstock.backend.kafka.SmartStockTopics;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleItem;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.port.SaleReturnStockLine;
import com.smartstock.backend.sales.port.SalesReturnInventoryPort;
import com.smartstock.backend.sales.returns.dto.RefundCommandResult;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemRequest;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.entity.SalesReturnItem;
import com.smartstock.backend.sales.returns.entity.SalesReturnStatus;
import com.smartstock.backend.sales.returns.mapper.SalesReturnMapper;
import com.smartstock.backend.sales.returns.repository.RefundRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnItemRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class SalesReturnCommandWorker {
    private static final BigDecimal ZERO = new BigDecimal("0.0000");
    private static final int SCALE = 4;
    private static final int MAX_INTEGER_DIGITS = 15;

    private final SaleRepository saleRepository;
    private final SalesReturnRepository salesReturnRepository;
    private final SalesReturnItemRepository salesReturnItemRepository;
    private final RefundRepository refundRepository;
    private final SalesReturnInventoryPort inventoryPort;
    private final AuditLogWriter auditLogWriter;
    private final SalesReturnMapper salesReturnMapper;
    private final PostCommitEventPublisher eventPublisher;

    public SalesReturnCommandWorker(
        SaleRepository saleRepository,
        SalesReturnRepository salesReturnRepository,
        SalesReturnItemRepository salesReturnItemRepository,
        RefundRepository refundRepository,
        SalesReturnInventoryPort inventoryPort,
        AuditLogWriter auditLogWriter,
        SalesReturnMapper salesReturnMapper
    ) {
        this(
            saleRepository,
            salesReturnRepository,
            salesReturnItemRepository,
            refundRepository,
            inventoryPort,
            auditLogWriter,
            salesReturnMapper,
            PostCommitEventPublisher.noop()
        );
    }

    @Autowired
    public SalesReturnCommandWorker(
        SaleRepository saleRepository,
        SalesReturnRepository salesReturnRepository,
        SalesReturnItemRepository salesReturnItemRepository,
        RefundRepository refundRepository,
        SalesReturnInventoryPort inventoryPort,
        AuditLogWriter auditLogWriter,
        SalesReturnMapper salesReturnMapper,
        PostCommitEventPublisher eventPublisher
    ) {
        this.saleRepository = saleRepository;
        this.salesReturnRepository = salesReturnRepository;
        this.salesReturnItemRepository = salesReturnItemRepository;
        this.refundRepository = refundRepository;
        this.inventoryPort = inventoryPort;
        this.auditLogWriter = auditLogWriter;
        this.salesReturnMapper = salesReturnMapper;
        this.eventPublisher = eventPublisher != null ? eventPublisher : PostCommitEventPublisher.noop();
    }

    @Transactional
    public SalesReturnCommandResult createReturn(
        Long saleId, SalesReturnCreateRequest request, String idempotencyKey, String requestHash
    ) {
        validateReturnRequest(saleId, request);
        User actor = authenticatedUser();
        Sale sale = saleRepository.findLockedById(saleId).orElseThrow(() -> saleNotFound(saleId));
        SalesReturn existing = salesReturnRepository.findDetailedByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            return replay(existing, saleId, requestHash);
        }
        if (sale.getStatus() != SaleStatus.COMPLETED && sale.getStatus() != SaleStatus.PARTIALLY_RETURNED) {
            throw new BusinessRuleException(
                "SALE_RETURN_NOT_ALLOWED", "Returns are allowed only for completed or partially returned sales."
            );
        }

        Map<Long, SaleItem> saleItems = new HashMap<>();
        sale.getItems().forEach(item -> saleItems.put(item.getId(), item));
        Map<Long, BigDecimal> priorQuantities = new HashMap<>();
        Map<Long, BigDecimal> requestedQuantities = new HashMap<>();
        List<PreparedItem> preparedItems = new ArrayList<>();
        BigDecimal returnValue = ZERO;

        for (SalesReturnItemRequest itemRequest : request.items()) {
            SaleItem saleItem = saleItems.get(itemRequest.saleItemId());
            if (saleItem == null) {
                throw new ResourceNotFoundException(
                    "RESOURCE_NOT_FOUND", "Sale item with id '" + itemRequest.saleItemId() + "' was not found."
                );
            }
            validateQuantity(itemRequest.quantity());
            BigDecimal previouslyReturned = completedQuantity(saleItem.getId());
            BigDecimal remaining = saleItem.getQuantity().subtract(previouslyReturned);
            if (itemRequest.quantity().compareTo(remaining) > 0) {
                throw new BusinessRuleException(
                    "SALE_RETURN_QUANTITY_EXCEEDED", "The return quantity exceeds the remaining sold quantity."
                );
            }
            BigDecimal previousValue = completedReturnValue(saleItem.getId());
            BigDecimal lineValue = returnValue(saleItem, itemRequest.quantity(), previouslyReturned, previousValue);
            returnValue = checkedAdd(returnValue, lineValue, "Return value exceeds DECIMAL(19,4) limits.");
            priorQuantities.put(saleItem.getId(), previouslyReturned);
            requestedQuantities.put(saleItem.getId(), itemRequest.quantity());
            preparedItems.add(new PreparedItem(
                saleItem, itemRequest.quantity(), previouslyReturned, itemRequest.disposition(), lineValue
            ));
        }
        if (returnValue.compareTo(sale.getTotalAmount().subtract(sale.getAmountReturned())) > 0) {
            throw new BusinessRuleException(
                "SALE_RETURN_VALUE_EXCEEDED", "The return value exceeds the remaining sale value."
            );
        }

        boolean fullyReturned = sale.getItems().stream().allMatch(item -> {
            BigDecimal previous = priorQuantities.computeIfAbsent(item.getId(), this::completedQuantity);
            BigDecimal requested = requestedQuantities.getOrDefault(item.getId(), ZERO);
            return previous.add(requested).compareTo(item.getQuantity()) >= 0;
        });
        SalesReturn salesReturn = new SalesReturn(
            sale, actor, "RET-" + UUID.randomUUID(), request.reason().trim(), returnValue,
            idempotencyKey, requestHash
        );
        preparedItems.forEach(item -> salesReturn.addItem(new SalesReturnItem(
            item.saleItem(), item.quantity(), item.previouslyReturnedQuantity(), item.disposition(), item.returnValue()
        )));
        salesReturnRepository.saveAndFlush(salesReturn);

        Map<Long, BigDecimal> restockQuantities = new TreeMap<>();
        for (PreparedItem item : preparedItems) {
            if (item.disposition() == ReturnDisposition.RESTOCK) {
                restockQuantities.merge(item.saleItem().getProduct().getId(), item.quantity(), BigDecimal::add);
            }
        }
        if (!restockQuantities.isEmpty()) {
            List<SaleReturnStockLine> stockLines = restockQuantities.entrySet().stream()
                .map(entry -> new SaleReturnStockLine(entry.getKey(), entry.getValue()))
                .toList();
            inventoryPort.restoreForReturn(salesReturn.getId(), actor.getId(), stockLines);
        }

        sale.recordReturn(returnValue, fullyReturned);
        saleRepository.saveAndFlush(sale);
        auditLogWriter.write(actor.getId(), "SALE_RETURN_CREATED", "SALES_RETURN", salesReturn.getId(), Map.of(
            "returnNumber", salesReturn.getReturnNumber(),
            "saleId", sale.getId(),
            "returnValueAmount", returnValue,
            "items", preparedItems.stream().map(item -> Map.of(
                "saleItemId", item.saleItem().getId(),
                "quantity", item.quantity(),
                "disposition", item.disposition().name()
            )).toList()
        ));
        return new SalesReturnCommandResult(salesReturnMapper.toResponse(salesReturn, ZERO), false);
    }

    @Transactional
    public RefundCommandResult recordRefund(
        Long saleId, Long returnId, RefundCreateRequest request, String idempotencyKey, String requestHash
    ) {
        validateRefundRequest(saleId, returnId, request);
        User actor = authenticatedUser();
        Sale sale = saleRepository.findLockedById(saleId).orElseThrow(() -> saleNotFound(saleId));
        Refund previous = refundRepository.findDetailedByIdempotencyKey(idempotencyKey).orElse(null);
        if (previous != null) {
            if (!requestHash.equals(previous.getRequestHash()) || !saleId.equals(previous.getSalesReturn().getSale().getId())) {
                throw new DuplicateResourceException(
                    "IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different refund."
                );
            }
            return new RefundCommandResult(salesReturnMapper.toResponse(previous), true);
        }
        SalesReturn salesReturn = salesReturnRepository.findDetailedByIdAndSaleId(returnId, saleId).orElseThrow(() ->
            new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Sales return with id '" + returnId + "' was not found."));
        if (salesReturn.getStatus() != SalesReturnStatus.COMPLETED) {
            throw new BusinessRuleException("REFUND_NOT_ALLOWED", "Only completed returns may be refunded.");
        }

        BigDecimal netSaleValue = sale.getTotalAmount().subtract(sale.getAmountReturned());
        BigDecimal netCollected = sale.getAmountPaid().subtract(sale.getAmountRefunded());
        BigDecimal refundableNow = netCollected.subtract(netSaleValue).max(ZERO);
        BigDecimal returnCreditRemaining = salesReturn.getReturnValueAmount()
            .subtract(refundRepository.sumAmountBySalesReturnId(returnId));
        BigDecimal refundLimit = refundableNow.min(returnCreditRemaining.max(ZERO));
        validateMoney(request.amount(), "Refund amount");
        if (request.amount().compareTo(refundLimit) > 0) {
            throw new BusinessRuleException(
                "REFUND_EXCEEDS_REFUNDABLE_AMOUNT", "The refund exceeds the amount currently refundable."
            );
        }

        String reference = request.referenceNumber() == null || request.referenceNumber().isBlank()
            ? null : request.referenceNumber().trim();
        Refund refund = refundRepository.saveAndFlush(new Refund(
            salesReturn, actor, "RF-" + UUID.randomUUID(), request.paymentMethod(), request.amount(), reference,
            idempotencyKey, requestHash
        ));
        sale.recordRefund(request.amount());
        saleRepository.saveAndFlush(sale);
        auditLogWriter.write(actor.getId(), "SALE_REFUND_RECORDED", "SALES_RETURN_REFUND", refund.getId(), Map.of(
            "refundNumber", refund.getRefundNumber(),
            "returnId", returnId,
            "saleId", saleId,
            "amount", request.amount(),
            "paymentMethod", request.paymentMethod().name()
        ));
        String aggregateId = String.valueOf(refund.getId());
        eventPublisher.publish(
            SmartStockTopics.SALES_RETURN_REFUNDED,
            aggregateId,
            DomainEventEnvelope.of(
                "SALES_RETURN_REFUNDED",
                SmartStockTopics.SALES_RETURN_REFUNDED,
                "SALES_RETURN_REFUND",
                aggregateId,
                new SalesReturnRefundedEvent(
                    refund.getId(),
                    refund.getRefundNumber(),
                    salesReturn.getId(),
                    salesReturn.getReturnNumber(),
                    sale.getId(),
                    sale.getInvoiceNumber(),
                    request.amount(),
                    request.paymentMethod().name(),
                    reference,
                    actor.getId()
                )
            )
        );
        return new RefundCommandResult(salesReturnMapper.toResponse(refund), false);
    }

    private SalesReturnCommandResult replay(SalesReturn existing, Long saleId, String requestHash) {
        if (!saleId.equals(existing.getSale().getId()) || !requestHash.equals(existing.getRequestHash())) {
            throw new DuplicateResourceException(
                "IDEMPOTENCY_KEY_REUSED", "The idempotency key was already used for a different return."
            );
        }
        BigDecimal refunded = refundRepository.sumAmountBySalesReturnId(existing.getId());
        return new SalesReturnCommandResult(salesReturnMapper.toResponse(existing, refunded), true);
    }

    private BigDecimal returnValue(
        SaleItem saleItem, BigDecimal quantity, BigDecimal previouslyReturned, BigDecimal previouslyReturnedValue
    ) {
        if (previouslyReturned.add(quantity).compareTo(saleItem.getQuantity()) == 0) {
            return saleItem.getLineTotal().subtract(previouslyReturnedValue).setScale(SCALE);
        }
        return saleItem.getLineTotal().multiply(quantity)
            .divide(saleItem.getQuantity(), SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal completedQuantity(Long saleItemId) {
        BigDecimal quantity = salesReturnItemRepository.sumCompletedQuantityBySaleItemId(saleItemId);
        return quantity == null ? ZERO : quantity;
    }

    private BigDecimal completedReturnValue(Long saleItemId) {
        BigDecimal value = salesReturnItemRepository.sumCompletedReturnValueBySaleItemId(saleItemId);
        return value == null ? ZERO : value;
    }

    private void validateReturnRequest(Long saleId, SalesReturnCreateRequest request) {
        if (saleId == null || saleId <= 0 || request == null || request.items() == null
            || request.items().isEmpty() || request.items().size() > 100
            || request.reason() == null || request.reason().isBlank() || request.reason().trim().length() > 255) {
            throw new InvalidRequestException("A sale, return reason, and between 1 and 100 return lines are required.");
        }
        HashSet<Long> itemIds = new HashSet<>();
        for (SalesReturnItemRequest item : request.items()) {
            if (item == null || item.saleItemId() == null || item.saleItemId() <= 0 || item.disposition() == null) {
                throw new InvalidRequestException("Each return line requires a sale item, quantity, and disposition.");
            }
            if (!itemIds.add(item.saleItemId())) {
                throw new InvalidRequestException("A sale item may appear only once in a return.");
            }
            validateQuantity(item.quantity());
        }
    }

    private void validateRefundRequest(Long saleId, Long returnId, RefundCreateRequest request) {
        if (saleId == null || saleId <= 0 || returnId == null || returnId <= 0 || request == null
            || request.paymentMethod() == null || request.amount() == null
            || request.referenceNumber() != null && request.referenceNumber().length() > 100) {
            throw new InvalidRequestException("A sale, return, payment method, and refund amount are required.");
        }
    }

    private void validateQuantity(BigDecimal quantity) {
        validateDecimal(quantity, "Return quantity");
        if (quantity.signum() <= 0) {
            throw new InvalidRequestException("Return quantity must be greater than zero.");
        }
    }

    private void validateMoney(BigDecimal amount, String label) {
        validateDecimal(amount, label);
        if (amount.signum() <= 0) {
            throw new InvalidRequestException(label + " must be greater than zero.");
        }
    }

    private void validateDecimal(BigDecimal value, String label) {
        if (value == null || value.scale() > SCALE || value.precision() - value.scale() > MAX_INTEGER_DIGITS) {
            throw new InvalidRequestException(label + " must fit DECIMAL(19,4) without rounding.");
        }
    }

    private BigDecimal checkedAdd(BigDecimal total, BigDecimal value, String message) {
        BigDecimal sum = total.add(value).setScale(SCALE);
        if (sum.precision() - sum.scale() > MAX_INTEGER_DIGITS) {
            throw new InvalidRequestException(message);
        }
        return sum;
    }

    private User authenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof User user) || user.getId() == null || !user.isActive()) {
            throw new BusinessRuleException("SALE_AUTHENTICATED_USER_REQUIRED", "An active authenticated user is required.");
        }
        return user;
    }

    private ResourceNotFoundException saleNotFound(Long saleId) {
        return new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Sale with id '" + saleId + "' was not found.");
    }

    private record PreparedItem(
        SaleItem saleItem,
        BigDecimal quantity,
        BigDecimal previouslyReturnedQuantity,
        ReturnDisposition disposition,
        BigDecimal returnValue
    ) {
    }
}