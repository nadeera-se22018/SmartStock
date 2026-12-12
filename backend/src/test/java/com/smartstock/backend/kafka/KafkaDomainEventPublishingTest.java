package com.smartstock.backend.kafka;

import com.smartstock.backend.auth.entity.Role;
import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.auth.repository.UserRepository;
import com.smartstock.backend.common.audit.AuditLogWriter;
import com.smartstock.backend.customer.repository.CustomerRepository;
import com.smartstock.backend.inventory.dto.StockAdjustmentDirection;
import com.smartstock.backend.inventory.dto.StockAdjustmentRequest;
import com.smartstock.backend.inventory.entity.InventoryBalance;
import com.smartstock.backend.inventory.entity.StockMovement;
import com.smartstock.backend.inventory.mapper.InventoryMapper;
import com.smartstock.backend.inventory.repository.InventoryBalanceRepository;
import com.smartstock.backend.inventory.repository.StockMovementRepository;
import com.smartstock.backend.inventory.service.InventoryServiceImpl;
import com.smartstock.backend.kafka.event.GoodsReceivedEvent;
import com.smartstock.backend.kafka.event.InventoryLowStockEvent;
import com.smartstock.backend.kafka.event.InventoryUpdatedEvent;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;
import com.smartstock.backend.product.entity.Product;
import com.smartstock.backend.product.repository.ProductRepository;
import com.smartstock.backend.purchasing.dto.GoodsReceiptCreateRequest;
import com.smartstock.backend.purchasing.dto.GoodsReceiptItemRequest;
import com.smartstock.backend.purchasing.dto.GoodsReceiptResponse;
import com.smartstock.backend.purchasing.dto.PurchaseStatus;
import com.smartstock.backend.purchasing.entity.GoodsReceipt;
import com.smartstock.backend.purchasing.entity.PurchaseOrder;
import com.smartstock.backend.purchasing.entity.PurchaseOrderItem;
import com.smartstock.backend.purchasing.mapper.PurchaseMapper;
import com.smartstock.backend.purchasing.port.InventoryReceivingPort;
import com.smartstock.backend.purchasing.repository.GoodsReceiptRepository;
import com.smartstock.backend.purchasing.repository.PurchaseOrderRepository;
import com.smartstock.backend.purchasing.service.PurchaseServiceImpl;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleItemRequest;
import com.smartstock.backend.sales.entity.BusinessSettings;
import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleItem;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.port.SaleStockLine;
import com.smartstock.backend.sales.port.SalesInventoryPort;
import com.smartstock.backend.sales.port.SalesReturnInventoryPort;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import com.smartstock.backend.sales.repository.PaymentRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.mapper.SalesReturnMapper;
import com.smartstock.backend.sales.returns.repository.RefundRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnItemRepository;
import com.smartstock.backend.sales.returns.repository.SalesReturnRepository;
import com.smartstock.backend.sales.returns.service.SalesReturnCommandWorker;
import com.smartstock.backend.sales.service.InvoiceNumberGenerator;
import com.smartstock.backend.sales.service.SaleCommandWorker;
import com.smartstock.backend.sales.service.SalePricingCalculator;
import com.smartstock.backend.supplier.entity.Supplier;
import com.smartstock.backend.supplier.repository.SupplierRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaDomainEventPublishingTest {

    @Mock
    private PostCommitEventPublisher eventPublisher;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void saleCreationEmitsSaleCreatedEvent() {
        SaleRepository saleRepository = mock(SaleRepository.class);
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        CustomerRepository customerRepository = mock(CustomerRepository.class);
        BusinessSettingsRepository settingsRepository = mock(BusinessSettingsRepository.class);
        SalesInventoryPort inventoryPort = mock(SalesInventoryPort.class);

        SaleCommandWorker worker = new SaleCommandWorker(
            saleRepository,
            paymentRepository,
            productRepository,
            customerRepository,
            new InvoiceNumberGenerator(settingsRepository),
            new SalePricingCalculator(),
            inventoryPort,
            new SaleMapper(),
            eventPublisher
        );

        User actor = authenticatedUser(41L, "MANAGER");
        Product product = new Product(
            "SKU-7", null, "Milk", null,
            new BigDecimal("10.0000"), new BigDecimal("20.0000"), new BigDecimal("5.0000"), null
        );
        ReflectionTestUtils.setField(product, "id", 7L);
        BusinessSettings settings = new BusinessSettings("SmartStock", "USD", new BigDecimal("0.0000"), "INV", 12L);

        when(productRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(product));
        when(settingsRepository.findAllForUpdate()).thenReturn(List.of(settings));
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            ReflectionTestUtils.setField(sale, "id", 44L);
            return sale;
        });

        worker.create(
            new SaleCreateRequest(null, List.of(new SaleItemRequest(7L, new BigDecimal("2.0000"), null)), null, null),
            "key-123456789012345678901234567890123",
            "hash"
        );

        ArgumentCaptor<DomainEventEnvelope<?>> captor = ArgumentCaptor.forClass(DomainEventEnvelope.class);
        verify(eventPublisher).publish(eq(SmartStockTopics.SALES_CREATED), eq("44"), captor.capture());
        DomainEventEnvelope<?> envelope = captor.getValue();
        assertEquals("SALE_CREATED", envelope.eventType());
        assertEquals("44", envelope.aggregateId());
        SaleCreatedEvent payload = assertInstanceOf(SaleCreatedEvent.class, envelope.payload());
        assertEquals(44L, payload.saleId());
        assertEquals("INV-000012", payload.invoiceNumber());
        assertEquals(actor.getId(), payload.cashierId());
        assertEquals(1, payload.itemCount());
    }

    @Test
    void inventoryDecreaseAtOrBelowReorderLevelEmitsUpdatedAndLowStockEvents() {
        InventoryBalanceRepository balanceRepository = mock(InventoryBalanceRepository.class);
        StockMovementRepository movementRepository = mock(StockMovementRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);

        InventoryServiceImpl service = new InventoryServiceImpl(
            balanceRepository, movementRepository, productRepository, new InventoryMapper(), eventPublisher
        );

        authenticatedUser(41L, "MANAGER");
        Product product = new Product(
            "SKU-7", null, "Milk", null,
            new BigDecimal("10.0000"), new BigDecimal("20.0000"), new BigDecimal("5.0000"), null
        );
        ReflectionTestUtils.setField(product, "id", 7L);
        InventoryBalance balance = new InventoryBalance(product);
        ReflectionTestUtils.setField(balance, "quantityOnHand", new BigDecimal("7.0000"));

        when(movementRepository.findByIdempotencyKey("key-123456789012345678901234567890123")).thenReturn(Optional.empty());
        when(movementRepository.findByIdempotencyKeyForUpdate("key-123456789012345678901234567890123")).thenReturn(Optional.empty());
        when(productRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(product));
        when(balanceRepository.findByProductIdForUpdate(7L)).thenReturn(Optional.of(balance));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> {
            StockMovement m = invocation.getArgument(0);
            ReflectionTestUtils.setField(m, "id", 99L);
            return m;
        });

        service.adjust(
            new StockAdjustmentRequest(7L, StockAdjustmentDirection.OUT, new BigDecimal("2.0000"), "damaged"),
            "key-123456789012345678901234567890123"
        );

        ArgumentCaptor<DomainEventEnvelope<?>> updatedCaptor = ArgumentCaptor.forClass(DomainEventEnvelope.class);
        verify(eventPublisher).publish(eq(SmartStockTopics.INVENTORY_UPDATED), eq("7"), updatedCaptor.capture());
        InventoryUpdatedEvent updated = assertInstanceOf(InventoryUpdatedEvent.class, updatedCaptor.getValue().payload());
        assertEquals(99L, updated.movementId());
        assertEquals(new BigDecimal("5.0000"), updated.quantityAfter());

        ArgumentCaptor<DomainEventEnvelope<?>> lowStockCaptor = ArgumentCaptor.forClass(DomainEventEnvelope.class);
        verify(eventPublisher).publish(eq(SmartStockTopics.INVENTORY_LOW_STOCK), eq("7"), lowStockCaptor.capture());
        InventoryLowStockEvent lowStock = assertInstanceOf(InventoryLowStockEvent.class, lowStockCaptor.getValue().payload());
        assertEquals(7L, lowStock.productId());
        assertEquals(new BigDecimal("5.0000"), lowStock.quantityOnHand());
        assertEquals(new BigDecimal("5.0000"), lowStock.reorderLevel());
    }

    @Test
    void inventorySaleDeductionAboveReorderLevelEmitsOnlyUpdatedEvent() {
        InventoryBalanceRepository balanceRepository = mock(InventoryBalanceRepository.class);
        StockMovementRepository movementRepository = mock(StockMovementRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);

        InventoryServiceImpl service = new InventoryServiceImpl(
            balanceRepository, movementRepository, productRepository, new InventoryMapper(), eventPublisher
        );

        Product product = new Product(
            "SKU-8", null, "Bread", null,
            new BigDecimal("2.0000"), new BigDecimal("5.0000"), new BigDecimal("5.0000"), null
        );
        ReflectionTestUtils.setField(product, "id", 8L);
        InventoryBalance balance = new InventoryBalance(product);
        ReflectionTestUtils.setField(balance, "quantityOnHand", new BigDecimal("20.0000"));

        when(productRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(product));
        when(balanceRepository.findByProductIdForUpdate(8L)).thenReturn(Optional.of(balance));
        when(movementRepository.save(any(StockMovement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.deductForSale(50L, 41L, List.of(new SaleStockLine(8L, new BigDecimal("2.0000"))));

        verify(eventPublisher).publish(eq(SmartStockTopics.INVENTORY_UPDATED), eq("8"), any(DomainEventEnvelope.class));
        verify(eventPublisher, never()).publish(eq(SmartStockTopics.INVENTORY_LOW_STOCK), any(), any());
    }

    @Test
    void goodsReceiptEmitsGoodsReceivedEvent() {
        PurchaseOrderRepository poRepository = mock(PurchaseOrderRepository.class);
        GoodsReceiptRepository receiptRepository = mock(GoodsReceiptRepository.class);
        SupplierRepository supplierRepository = mock(SupplierRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        PurchaseMapper purchaseMapper = mock(PurchaseMapper.class);
        InventoryReceivingPort receivingPort = mock(InventoryReceivingPort.class);

        PurchaseServiceImpl service = new PurchaseServiceImpl(
            poRepository, receiptRepository, supplierRepository, productRepository,
            userRepository, purchaseMapper, receivingPort, eventPublisher
        );

        Supplier supplier = new Supplier("Acme", "acme", "Jane", "jane@acme.test", "555", "Main");
        ReflectionTestUtils.setField(supplier, "id", 1L);
        Product product = new Product(
            "HAMMER-01", null, "Hammer", null,
            new BigDecimal("5.0000"), new BigDecimal("10.0000"), BigDecimal.ZERO, null
        );
        ReflectionTestUtils.setField(product, "id", 3L);
        User actor = new User("manager", "manager@smartstock.local", "hash", "Manager", null);
        ReflectionTestUtils.setField(actor, "id", 7L);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("manager", "n/a", List.of())
        );

        PurchaseOrder order = new PurchaseOrder("PO-2026-1", supplier, 7L, LocalDate.of(2026, 4, 1), null, null);
        ReflectionTestUtils.setField(order, "id", 10L);
        PurchaseOrderItem item = new PurchaseOrderItem(order, product, new BigDecimal("5.0000"), new BigDecimal("4.0000"));
        ReflectionTestUtils.setField(item, "id", 20L);
        order.addItem(item);
        order.submit();

        when(poRepository.findLockedById(10L)).thenReturn(Optional.of(order));
        when(poRepository.findWithDetailsById(10L)).thenReturn(Optional.of(order));
        when(supplierRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(supplier));
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(actor));
        when(receiptRepository.saveAndFlush(any(GoodsReceipt.class))).thenAnswer(invocation -> {
            GoodsReceipt receipt = invocation.getArgument(0);
            ReflectionTestUtils.setField(receipt, "id", 30L);
            return receipt;
        });
        when(purchaseMapper.toGoodsReceiptResponse(any(GoodsReceipt.class), eq(PurchaseStatus.RECEIVED)))
            .thenReturn(mock(GoodsReceiptResponse.class));

        service.receiveGoods(
            10L,
            new GoodsReceiptCreateRequest(
                Instant.parse("2026-04-02T10:00:00Z"),
                "received ok",
                List.of(new GoodsReceiptItemRequest(20L, new BigDecimal("5.0000")))
            ),
            null
        );

        ArgumentCaptor<DomainEventEnvelope<?>> captor = ArgumentCaptor.forClass(DomainEventEnvelope.class);
        verify(eventPublisher).publish(eq(SmartStockTopics.PURCHASING_GOODS_RECEIVED), eq("30"), captor.capture());
        GoodsReceivedEvent payload = assertInstanceOf(GoodsReceivedEvent.class, captor.getValue().payload());
        assertEquals(30L, payload.goodsReceiptId());
        assertEquals(10L, payload.purchaseOrderId());
        assertEquals("RECEIVED", payload.purchaseStatusAfterReceipt());
        assertEquals(1, payload.items().size());
        assertEquals(3L, payload.items().get(0).productId());
    }

    @Test
    void refundCreationEmitsSalesReturnRefundedEvent() {
        SaleRepository saleRepository = mock(SaleRepository.class);
        SalesReturnRepository salesReturnRepository = mock(SalesReturnRepository.class);
        SalesReturnItemRepository salesReturnItemRepository = mock(SalesReturnItemRepository.class);
        RefundRepository refundRepository = mock(RefundRepository.class);
        SalesReturnInventoryPort inventoryPort = mock(SalesReturnInventoryPort.class);
        AuditLogWriter auditLogWriter = mock(AuditLogWriter.class);

        SalesReturnCommandWorker worker = new SalesReturnCommandWorker(
            saleRepository, salesReturnRepository, salesReturnItemRepository, refundRepository,
            inventoryPort, auditLogWriter, new SalesReturnMapper(), eventPublisher
        );

        User actor = authenticatedUser(41L, "MANAGER");
        Product product = new Product(
            "SKU-7", null, "Milk", null,
            new BigDecimal("2.0000"), new BigDecimal("10.0000"), BigDecimal.ZERO.setScale(4), null
        );
        ReflectionTestUtils.setField(product, "id", 7L);
        Sale sale = new Sale(
            null, actor, "INV-000044", null, null,
            new BigDecimal("50.0000"), new BigDecimal("0.0000"), new BigDecimal("0.0000"), new BigDecimal("50.0000"),
            "USD", "SmartStock", null, null, null, null, null, null, null
        );
        ReflectionTestUtils.setField(sale, "id", 44L);
        SaleItem saleItem = new SaleItem(
            product, new BigDecimal("5.0000"), new BigDecimal("10.0000"), new BigDecimal("2.0000"),
            new BigDecimal("0.0000"), new BigDecimal("0.0000"), new BigDecimal("50.0000"),
            new BigDecimal("0.0000"), new BigDecimal("0.0000"), new BigDecimal("50.0000")
        );
        ReflectionTestUtils.setField(saleItem, "id", 77L);
        sale.addItem(saleItem);
        sale.recordAmountPaid(new BigDecimal("50.0000"));
        sale.recordReturn(new BigDecimal("20.0000"), false);

        SalesReturn salesReturn = new SalesReturn(
            sale, actor, "RET-1", "defective", new BigDecimal("20.0000"),
            "123e4567-e89b-12d3-a456-426614174000", "ret-hash"
        );
        ReflectionTestUtils.setField(salesReturn, "id", 91L);

        when(saleRepository.findLockedById(44L)).thenReturn(Optional.of(sale));
        when(refundRepository.findDetailedByIdempotencyKey("223e4567-e89b-12d3-a456-426614174000"))
            .thenReturn(Optional.empty());
        when(salesReturnRepository.findDetailedByIdAndSaleId(91L, 44L)).thenReturn(Optional.of(salesReturn));
        when(refundRepository.sumAmountBySalesReturnId(91L)).thenReturn(BigDecimal.ZERO.setScale(4));
        when(refundRepository.saveAndFlush(any(Refund.class))).thenAnswer(invocation -> {
            Refund refund = invocation.getArgument(0);
            ReflectionTestUtils.setField(refund, "id", 101L);
            return refund;
        });

        worker.recordRefund(
            44L,
            91L,
            new RefundCreateRequest(PaymentMethod.CASH, new BigDecimal("20.0000"), "REF-1"),
            "223e4567-e89b-12d3-a456-426614174000",
            "refund-hash"
        );

        ArgumentCaptor<DomainEventEnvelope<?>> captor = ArgumentCaptor.forClass(DomainEventEnvelope.class);
        verify(eventPublisher).publish(eq(SmartStockTopics.SALES_RETURN_REFUNDED), eq("101"), captor.capture());
        SalesReturnRefundedEvent payload = assertInstanceOf(SalesReturnRefundedEvent.class, captor.getValue().payload());
        assertEquals(101L, payload.refundId());
        assertEquals(91L, payload.salesReturnId());
        assertEquals(44L, payload.saleId());
        assertEquals(new BigDecimal("20.0000"), payload.amount());
        assertEquals("CASH", payload.paymentMethod());
        assertTrue(payload.refundNumber().startsWith("RF-"));
    }

    private User authenticatedUser(Long id, String roleName) {
        User actor = new User("user-" + id, "user" + id + "@example.test", "hash", "Test", "User");
        actor.getRoles().add(new Role(roleName, roleName));
        ReflectionTestUtils.setField(actor, "id", id);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(actor, "hash", actor.getAuthorities())
        );
        return actor;
    }
}
