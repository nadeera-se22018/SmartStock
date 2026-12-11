package com.smartstock.backend.sales.service;

import com.smartstock.backend.auth.entity.Role;
import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.customer.repository.CustomerRepository;
import com.smartstock.backend.product.entity.Product;
import com.smartstock.backend.product.repository.ProductRepository;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleItemRequest;
import com.smartstock.backend.sales.entity.BusinessSettings;
import com.smartstock.backend.sales.entity.Payment;
import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.port.SalesInventoryPort;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import com.smartstock.backend.sales.repository.PaymentRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleCommandWorkerTest {
    @Mock private SaleRepository saleRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ProductRepository productRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private BusinessSettingsRepository settingsRepository;
    @Mock private SalesInventoryPort inventoryPort;

    private SaleCommandWorker worker;
    private Product product;
    private BusinessSettings settings;

    @BeforeEach
    void setUp() {
        worker = new SaleCommandWorker(
            saleRepository, paymentRepository, productRepository, customerRepository,
            new InvoiceNumberGenerator(settingsRepository), new SalePricingCalculator(),
            inventoryPort, new SaleMapper()
        );
        product = new Product("SKU-7", null, "Milk", null, new BigDecimal("10.0000"),
            new BigDecimal("19.9950"), BigDecimal.ZERO.setScale(4), null);
        ReflectionTestUtils.setField(product, "id", 7L);
        settings = new BusinessSettings("SmartStock", "USD", new BigDecimal("7.5000"), "INV", 42L);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsSaleWithServerCalculatedTaxAndPersistedProductSnapshots() {
        authenticate("MANAGER");
        stubCatalogAndSettings();
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            ReflectionTestUtils.setField(sale, "id", 44L);
            return sale;
        });

        var response = worker.create(
            new SaleCreateRequest(null, List.of(new SaleItemRequest(
                7L, new BigDecimal("2.0000"), new BigDecimal("10.0000")
            )), null, null),
            "key-123456789012345678901234567890123", "request-hash"
        );

        assertEquals("INV-000042", response.invoiceNumber());
        assertEquals(new BigDecimal("39.9900"), response.subtotal());
        assertEquals(new BigDecimal("3.9990"), response.discountAmount());
        assertEquals(new BigDecimal("2.6993"), response.taxAmount());
        assertEquals(new BigDecimal("38.6903"), response.totalAmount());
        assertEquals("SKU-7", response.items().getFirst().productSku());
        assertEquals("Milk", response.items().getFirst().productName());
        assertEquals(new BigDecimal("7.5000"), response.items().getFirst().taxRate());
        assertEquals(43L, settings.getNextInvoiceNumber());
        verify(inventoryPort).deductForSale(44L, 41L, List.of(
            new com.smartstock.backend.sales.port.SaleStockLine(7L, new BigDecimal("2.0000"))
        ));
    }

    @Test
    void rejectsSalesStaffDiscountBeforeAnySaleOrInventoryWrite() {
        authenticate("SALES_STAFF");
        stubCatalogAndSettings();

        assertThrows(AccessDeniedException.class, () -> worker.create(
            new SaleCreateRequest(null, List.of(new SaleItemRequest(
                7L, new BigDecimal("1.0000"), new BigDecimal("1.0000")
            )), null, null),
            "key-123456789012345678901234567890123", "request-hash"
        ));

        verify(saleRepository, never()).saveAndFlush(any(Sale.class));
        verify(inventoryPort, never()).deductForSale(any(), any(), any());
    }

    @Test
    void recordsPaymentAndUpdatesSaleBalance() {
        authenticate("MANAGER");
        User cashier = authenticatedActor();
        Sale sale = new Sale(
            null, cashier, "INV-000042", "sale-key", "sale-hash",
            new BigDecimal("10.0000"), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
            new BigDecimal("10.0000"), "USD", "SmartStock", null, null, null,
            null, null, null, null
        );
        ReflectionTestUtils.setField(sale, "id", 44L);
        when(saleRepository.findLockedById(44L)).thenReturn(Optional.of(sale));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            ReflectionTestUtils.setField(payment, "id", 71L);
            return payment;
        });
        when(saleRepository.saveAndFlush(sale)).thenReturn(sale);

        var response = worker.recordPayment(
            44L,
            new PaymentCreateRequest(PaymentMethod.CASH, new BigDecimal("4.0000"), "register-1"),
            "payment-key",
            "payment-hash"
        );

        assertEquals(71L, response.id());
        assertEquals(44L, response.saleId());
        assertEquals(new BigDecimal("4.0000"), response.amount());
        assertEquals(new BigDecimal("4.0000"), sale.getAmountPaid());
        assertEquals(PaymentStatus.PARTIALLY_PAID, sale.getPaymentStatus());
        verify(saleRepository).findLockedById(44L);
        verify(paymentRepository).save(any(Payment.class));
        verify(saleRepository).saveAndFlush(sale);
    }

    @Test
    void returnCreditPreventsPaymentBeyondNetAmountDue() {
        authenticate("MANAGER");
        Sale sale = new Sale(
            null, authenticatedActor(), "INV-000042", "sale-key", "sale-hash",
            new BigDecimal("100.0000"), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
            new BigDecimal("100.0000"), "USD", "SmartStock", null, null, null,
            null, null, null, null
        );
        ReflectionTestUtils.setField(sale, "id", 44L);
        sale.recordAmountPaid(new BigDecimal("60.0000"));
        sale.recordReturn(new BigDecimal("50.0000"), false);
        when(saleRepository.findLockedById(44L)).thenReturn(Optional.of(sale));

        assertThrows(BusinessRuleException.class, () -> worker.recordPayment(
            44L,
            new PaymentCreateRequest(PaymentMethod.CASH, new BigDecimal("0.0001"), null),
            "payment-key",
            "payment-hash"
        ));

        verify(paymentRepository, never()).save(any(Payment.class));
        verify(saleRepository, never()).saveAndFlush(sale);
    }

    @Test
    void propagatesInventoryFailureBeforeCompletingSaleWrites() {
        authenticate("MANAGER");
        stubCatalogAndSettings();
        BusinessRuleException stockFailure = new BusinessRuleException(
            "INVENTORY_STOCK_INSUFFICIENT", "Insufficient available stock."
        );
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            ReflectionTestUtils.setField(sale, "id", 44L);
            return sale;
        });
        doThrow(stockFailure).when(inventoryPort).deductForSale(anyLong(), anyLong(), anyList());

        BusinessRuleException thrown = assertThrows(BusinessRuleException.class, () -> worker.create(
            new SaleCreateRequest(null, List.of(new SaleItemRequest(
                7L, new BigDecimal("2.0000"), BigDecimal.ZERO.setScale(4)
            )), null, null),
            "key-123456789012345678901234567890123",
            "request-hash"
        ));

        assertSame(stockFailure, thrown);
        verify(saleRepository, times(1)).saveAndFlush(any(Sale.class));
        verify(inventoryPort).deductForSale(eq(44L), eq(41L), anyList());
    }

    private User authenticatedActor() {
        User actor = new User("cashier", "cashier@example.test", "hash", "Casey", "Cashier");
        ReflectionTestUtils.setField(actor, "id", 41L);
        return actor;
    }

    private void stubCatalogAndSettings() {
        when(productRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(product));
        when(settingsRepository.findAllForUpdate()).thenReturn(List.of(settings));
    }

    private void authenticate(String roleName) {
        User user = new User("cashier", "cashier@example.test", "hash", "Casey", "Cashier");
        user.getRoles().add(new Role(roleName, roleName));
        ReflectionTestUtils.setField(user, "id", 41L);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user, "hash", user.getAuthorities())
        );
    }
}