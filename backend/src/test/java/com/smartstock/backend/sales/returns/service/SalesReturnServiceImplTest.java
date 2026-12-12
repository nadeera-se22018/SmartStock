package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemRequest;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.mapper.SalesReturnMapper;
import com.smartstock.backend.sales.returns.repository.RefundRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesReturnServiceImplTest {
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000";

    @Mock private SalesReturnRepository salesReturnRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private SaleRepository saleRepository;
    @Mock private SalesReturnCommandWorker commandWorker;

    private SalesReturnServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SalesReturnServiceImpl(
            salesReturnRepository, refundRepository, saleRepository, commandWorker,
            new SalesReturnRequestHasher(), new SalesReturnMapper()
        );
    }

    @Test
    void identicalReturnRetryReturnsStoredResultWithoutRunningCommandAgain() {
        SalesReturnCreateRequest request = request("same reason");
        SalesReturn previous = previousReturn();
        when(salesReturnRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(previous));
        when(refundRepository.sumAmountBySalesReturnId(91L)).thenReturn(BigDecimal.ZERO.setScale(4));

        var result = service.createReturn(44L, request, KEY);

        assertEquals(true, result.replayed());
        assertEquals(91L, result.salesReturn().id());
        verify(commandWorker, never()).createReturn(org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void idempotencyKeyCannotBeReusedForDifferentReturnPayload() {
        when(salesReturnRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(previousReturn()));

        assertThrows(DuplicateResourceException.class, () -> service.createReturn(44L, request("changed reason"), KEY));
        verify(commandWorker, never()).createReturn(org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void identicalRefundRetryReturnsStoredResultWithoutRunningCommandAgain() {
        RefundCreateRequest request = refundRequest("5.0000");
        when(refundRepository.findDetailedByIdempotencyKey(KEY))
            .thenReturn(Optional.of(previousRefund(request)));

        var result = service.recordRefund(44L, 91L, request, KEY);

        assertTrue(result.replayed());
        assertEquals(101L, result.refund().id());
        verify(commandWorker, never()).recordRefund(any(), any(), any(), any(), any());
    }

    @Test
    void refundKeyCannotBeReusedForDifferentPayload() {
        RefundCreateRequest originalRequest = refundRequest("5.0000");
        when(refundRepository.findDetailedByIdempotencyKey(KEY))
            .thenReturn(Optional.of(previousRefund(originalRequest)));

        assertThrows(
            DuplicateResourceException.class,
            () -> service.recordRefund(44L, 91L, refundRequest("6.0000"), KEY)
        );

        verify(commandWorker, never()).recordRefund(any(), any(), any(), any(), any());
    }

    private SalesReturn previousReturn() {
        User actor = new User("sales", "sales@example.test", "hash", "Sales", "Staff");
        ReflectionTestUtils.setField(actor, "id", 41L);
        Sale sale = new Sale(null, actor, "INV-000044", null, null,
            new BigDecimal("20.0000"), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
            new BigDecimal("20.0000"), "USD", "SmartStock", null, null, null,
            null, null, null, null);
        ReflectionTestUtils.setField(sale, "id", 44L);
        SalesReturn previous = new SalesReturn(
            sale, actor, "RET-test", "same reason", BigDecimal.ONE.setScale(4), KEY,
            new SalesReturnRequestHasher().hashReturn(44L, request("same reason"))
        );
        ReflectionTestUtils.setField(previous, "id", 91L);
        return previous;
    }

    private SalesReturnCreateRequest request(String reason) {
        return new SalesReturnCreateRequest(reason, List.of(new SalesReturnItemRequest(
            77L, BigDecimal.ONE.setScale(4), ReturnDisposition.RESTOCK
        )));
    }

    private Refund previousRefund(RefundCreateRequest request) {
        SalesReturn priorReturn = previousReturn();
        Refund previous = new Refund(
            priorReturn,
            priorReturn.getProcessedBy(),
            "RF-existing",
            request.paymentMethod(),
            request.amount(),
            request.referenceNumber(),
            KEY,
            new SalesReturnRequestHasher().hashRefund(91L, request)
        );
        ReflectionTestUtils.setField(previous, "id", 101L);
        return previous;
    }

    private RefundCreateRequest refundRequest(String amount) {
        return new RefundCreateRequest(PaymentMethod.CASH, new BigDecimal(amount), "drawer-1");
    }
}