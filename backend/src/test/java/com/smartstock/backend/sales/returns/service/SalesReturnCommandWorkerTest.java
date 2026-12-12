package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.auth.entity.Role;
import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.audit.AuditLogWriter;
import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.product.entity.Product;
import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleItem;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.port.SaleReturnStockLine;
import com.smartstock.backend.sales.port.SalesReturnInventoryPort;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemRequest;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.ReturnDisposition;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.mapper.SalesReturnMapper;
import com.smartstock.backend.sales.returns.repository.RefundRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnItemRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesReturnCommandWorkerTest {
    private static final Long SALE_ID = 44L;
    private static final Long SALE_ITEM_ID = 77L;
    private static final Long ACTOR_ID = 41L;
    private static final Long RETURN_ID = 91L;
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000";

    @Mock private SaleRepository saleRepository;
    @Mock private SalesReturnRepository salesReturnRepository;
    @Mock private SalesReturnItemRepository salesReturnItemRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private SalesReturnInventoryPort inventoryPort;
    @Mock private AuditLogWriter auditLogWriter;

    private SalesReturnCommandWorker worker;
    private Sale sale;
    private SaleItem saleItem;
    private User actor;

    @BeforeEach
    void setUp() {
        worker = new SalesReturnCommandWorker(
            saleRepository, salesReturnRepository, salesReturnItemRepository, refundRepository,
            inventoryPort, auditLogWriter, new SalesReturnMapper()
        );
        actor = new User("cashier", "cashier@example.test", "hash", "Casey", "Cashier");
        actor.getRoles().add(new Role("SALES_STAFF", "Sales staff"));
        ReflectionTestUtils.setField(actor, "id", ACTOR_ID);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(actor, "hash", actor.getAuthorities())
        );
        Product product = new Product("SKU-7", null, "Milk", null, amount("2.0000"), amount("10.0000"),
            BigDecimal.ZERO.setScale(4), null);
        ReflectionTestUtils.setField(product, "id", 7L);
        sale = new Sale(null, actor, "INV-000044", null, null,
            amount("50.0000"), amount("0.0000"), amount("0.0000"), amount("50.0000"),
            "USD", "SmartStock", null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(sale, "id", SALE_ID);
        saleItem = new SaleItem(product, amount("5.0000"), amount("10.0000"), amount("2.0000"),
            amount("0.0000"), amount("0.0000"), amount("50.0000"), amount("0.0000"),
            amount("0.0000"), amount("50.0000"));
        ReflectionTestUtils.setField(saleItem, "id", SALE_ITEM_ID);
        sale.addItem(saleItem);
        lenient().when(saleRepository.findLockedById(SALE_ID)).thenReturn(Optional.of(sale));
        lenient().when(salesReturnRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.empty());
        lenient().when(salesReturnItemRepository.sumCompletedQuantityBySaleItemId(SALE_ITEM_ID))
            .thenReturn(amount("0.0000"));
        lenient().when(salesReturnItemRepository.sumCompletedReturnValueBySaleItemId(SALE_ITEM_ID))
            .thenReturn(amount("0.0000"));
        lenient().when(salesReturnRepository.saveAndFlush(any(SalesReturn.class))).thenAnswer(invocation -> {
            SalesReturn result = invocation.getArgument(0);
            ReflectionTestUtils.setField(result, "id", RETURN_ID);
            return result;
        });
        lenient().when(saleRepository.saveAndFlush(sale)).thenReturn(sale);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void partialRestockReturnUsesSaleSnapshotAndWritesMovementAndAudit() {
        SalesReturnCommandResult result = worker.createReturn(
            SALE_ID,
            new SalesReturnCreateRequest("damaged carton", List.of(new SalesReturnItemRequest(
                SALE_ITEM_ID, amount("2.0000"), ReturnDisposition.RESTOCK
            ))),
            KEY,
            "return-hash"
        );

        assertEquals(SaleStatus.PARTIALLY_RETURNED, sale.getStatus());
        assertEquals(amount("20.0000"), sale.getAmountReturned());
        assertEquals(amount("20.0000"), result.salesReturn().returnValueAmount());
        assertEquals(amount("0.0000"), result.salesReturn().items().getFirst().previouslyReturnedQuantity());
        verify(inventoryPort).restoreForReturn(RETURN_ID, ACTOR_ID, List.of(
            new SaleReturnStockLine(7L, amount("2.0000"))
        ));
        verify(auditLogWriter).write(eq(ACTOR_ID), eq("SALE_RETURN_CREATED"), eq("SALES_RETURN"),
            eq(RETURN_ID), any());
    }

    @Test
    void finalReturnUsesPersistedLineRemainderToAvoidRoundingDrift() {
        ReflectionTestUtils.setField(saleItem, "quantity", amount("3.0000"));
        ReflectionTestUtils.setField(saleItem, "lineTotal", amount("10.0000"));
        when(salesReturnItemRepository.sumCompletedQuantityBySaleItemId(SALE_ITEM_ID)).thenReturn(amount("1.0000"));
        when(salesReturnItemRepository.sumCompletedReturnValueBySaleItemId(SALE_ITEM_ID)).thenReturn(amount("3.3333"));

        SalesReturnCommandResult result = worker.createReturn(
            SALE_ID,
            new SalesReturnCreateRequest("remaining units", List.of(new SalesReturnItemRequest(
                SALE_ITEM_ID, amount("2.0000"), ReturnDisposition.DO_NOT_RESTOCK
            ))),
            KEY,
            "return-hash"
        );

        assertEquals(SaleStatus.RETURNED, sale.getStatus());
        assertEquals(amount("6.6667"), result.salesReturn().returnValueAmount());
        verify(inventoryPort, never()).restoreForReturn(any(), any(), any());
    }

    @Test
    void rejectsQuantityBeyondRemainingBeforeAnyWrites() {
        when(salesReturnItemRepository.sumCompletedQuantityBySaleItemId(SALE_ITEM_ID)).thenReturn(amount("3.0000"));

        assertThrows(BusinessRuleException.class, () -> worker.createReturn(
            SALE_ID,
            new SalesReturnCreateRequest("too many", List.of(new SalesReturnItemRequest(
                SALE_ITEM_ID, amount("3.0000"), ReturnDisposition.RESTOCK
            ))),
            KEY,
            "return-hash"
        ));

        verify(salesReturnRepository, never()).saveAndFlush(any());
        verify(inventoryPort, never()).restoreForReturn(any(), any(), any());
        verify(auditLogWriter, never()).write(any(), any(), any(), any(), any());
    }

    @Test
    void capsRefundByBothNetCollectionAndReturnCredit() {
        ReflectionTestUtils.setField(sale, "totalAmount", amount("100.0000"));
        sale.recordAmountPaid(amount("80.0000"));
        sale.recordReturn(amount("60.0000"), false);
        SalesReturn salesReturn = new SalesReturn(
            sale, actor, "RET-test", "damaged", amount("60.0000"), null, null
        );
        ReflectionTestUtils.setField(salesReturn, "id", RETURN_ID);
        when(salesReturnRepository.findDetailedByIdAndSaleId(RETURN_ID, SALE_ID)).thenReturn(Optional.of(salesReturn));
        when(refundRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.empty());
        when(refundRepository.sumAmountBySalesReturnId(RETURN_ID)).thenReturn(amount("0.0000"));

        assertThrows(BusinessRuleException.class, () -> worker.recordRefund(
            SALE_ID, RETURN_ID, new RefundCreateRequest(PaymentMethod.CASH, amount("41.0000"), null), KEY, "refund-hash"
        ));

        verify(refundRepository, never()).saveAndFlush(any(Refund.class));
        verify(auditLogWriter, never()).write(any(), any(), any(), any(), any());
    }

    @Test
    void recordsRefundWithinNetCapAndUpdatesSaleAccounting() {
        ReflectionTestUtils.setField(sale, "totalAmount", amount("100.0000"));
        sale.recordAmountPaid(amount("80.0000"));
        sale.recordReturn(amount("60.0000"), false);
        SalesReturn salesReturn = new SalesReturn(
            sale, actor, "RET-test", "damaged", amount("60.0000"), null, null
        );
        ReflectionTestUtils.setField(salesReturn, "id", RETURN_ID);
        when(salesReturnRepository.findDetailedByIdAndSaleId(RETURN_ID, SALE_ID)).thenReturn(Optional.of(salesReturn));
        when(refundRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.empty());
        when(refundRepository.sumAmountBySalesReturnId(RETURN_ID)).thenReturn(amount("0.0000"));
        when(refundRepository.saveAndFlush(any(Refund.class))).thenAnswer(invocation -> {
            Refund refund = invocation.getArgument(0);
            ReflectionTestUtils.setField(refund, "id", 101L);
            return refund;
        });

        var result = worker.recordRefund(
            SALE_ID, RETURN_ID, new RefundCreateRequest(PaymentMethod.CASH, amount("40.0000"), " drawer 1 "),
            KEY, "refund-hash"
        );

        assertEquals(amount("40.0000"), sale.getAmountRefunded());
        assertEquals(amount("0.0000"), sale.getAmountDue());
        assertEquals("drawer 1", result.refund().referenceNumber());
        verify(auditLogWriter).write(eq(ACTOR_ID), eq("SALE_REFUND_RECORDED"), eq("SALES_RETURN_REFUND"),
            eq(101L), any());
    }

    @Test
    void identicalRefundRetryReturnsExistingRefundWithoutWritingAgain() {
        SalesReturn existingReturn = new SalesReturn(
            sale, actor, "RET-existing", "damaged", amount("10.0000"), null, null
        );
        ReflectionTestUtils.setField(existingReturn, "id", RETURN_ID);
        Refund existingRefund = new Refund(
            existingReturn, actor, "RF-existing", PaymentMethod.CASH, amount("10.0000"),
            "register-1", KEY, "refund-hash"
        );
        ReflectionTestUtils.setField(existingRefund, "id", 101L);
        when(refundRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(existingRefund));

        var result = worker.recordRefund(
            SALE_ID,
            RETURN_ID,
            new RefundCreateRequest(PaymentMethod.CASH, amount("10.0000"), "register-1"),
            KEY,
            "refund-hash"
        );

        assertEquals(true, result.replayed());
        assertEquals(101L, result.refund().id());
        verify(refundRepository, never()).saveAndFlush(any(Refund.class));
        verify(saleRepository, never()).saveAndFlush(sale);
        verify(auditLogWriter, never()).write(any(), any(), any(), any(), any());
    }

    @Test
    void inventoryFailureStopsReturnFinalizationInsideTransactionalCommand() throws NoSuchMethodException {
        Transactional transaction = SalesReturnCommandWorker.class
            .getMethod(
                "createReturn",
                Long.class,
                SalesReturnCreateRequest.class,
                String.class,
                String.class
            )
            .getAnnotation(Transactional.class);

        assertNotNull(transaction);
        assertEquals(Propagation.REQUIRED, transaction.propagation());

        doThrow(new IllegalStateException("inventory unavailable"))
            .when(inventoryPort)
            .restoreForReturn(eq(RETURN_ID), eq(ACTOR_ID), any());

        assertThrows(IllegalStateException.class, () -> worker.createReturn(
            SALE_ID,
            new SalesReturnCreateRequest("restock", List.of(new SalesReturnItemRequest(
                SALE_ITEM_ID, amount("1.0000"), ReturnDisposition.RESTOCK
            ))),
            KEY,
            "return-hash"
        ));

        verify(salesReturnRepository).saveAndFlush(any(SalesReturn.class));
        verify(saleRepository, never()).saveAndFlush(sale);
        verify(auditLogWriter, never()).write(any(), any(), any(), any(), any());
    }

    private BigDecimal amount(String value) {
        return new BigDecimal(value);
    }
}