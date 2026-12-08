package com.smartstock.backend.sales.service;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleItemRequest;
import com.smartstock.backend.sales.entity.Payment;
import com.smartstock.backend.sales.entity.PaymentMethod;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.repository.PaymentRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaleServiceImplTest {
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000";

    @Mock private SaleRepository saleRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private SaleCommandWorker commandWorker;

    private SaleRequestHasher hasher;
    private SaleServiceImpl service;

    @BeforeEach
    void setUp() {
        hasher = new SaleRequestHasher();
        service = new SaleServiceImpl(
            saleRepository, paymentRepository, commandWorker, hasher, new SaleMapper(), new InvoiceRenderer()
        );
    }

    @Test
    void identicalSaleRetryReturnsPersistedSaleWithoutCallingWriter() {
        SaleCreateRequest request = request("1.0000");
        Sale existing = sale("INV-000042", hasher.hashSale(request));
        when(saleRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        var result = service.create(request, KEY);

        assertEquals(true, result.replayed());
        assertEquals("INV-000042", result.sale().invoiceNumber());
        verify(commandWorker, never()).create(request, KEY, hasher.hashSale(request));
    }

    @Test
    void reusingSaleKeyForDifferentPayloadReturnsConflict() {
        SaleCreateRequest request = request("2.0000");
        Sale existing = sale("INV-000042", hasher.hashSale(request("1.0000")));
        when(saleRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        assertThrows(DuplicateResourceException.class, () -> service.create(request, KEY));

        verify(commandWorker, never()).create(request, KEY, hasher.hashSale(request));
    }

    @Test
    void identicalPaymentRetryReturnsPersistedPaymentWithoutCallingWriter() {
        User actor = actor();
        Sale sale = sale("INV-000042", "sale-hash");
        PaymentCreateRequest request = new PaymentCreateRequest(PaymentMethod.CASH, new BigDecimal("2.0000"), "till-1");
        String hash = hasher.hashPayment(44L, request);
        Payment payment = new Payment(actor, PaymentMethod.CASH, new BigDecimal("2.0000"), "till-1", KEY, hash);
        sale.addPayment(payment);
        ReflectionTestUtils.setField(payment, "id", 71L);
        when(paymentRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(payment));

        var result = service.recordPayment(44L, request, KEY);

        assertEquals(true, result.replayed());
        assertEquals(71L, result.payment().id());
        verify(commandWorker, never()).recordPayment(44L, request, KEY, hash);
    }

    @Test
    void paymentRetryWithSameKeyAndDifferentPayloadReturnsConflict() {
        PaymentCreateRequest originalRequest =
            new PaymentCreateRequest(PaymentMethod.CASH, new BigDecimal("2.0000"), "till-1");
        PaymentCreateRequest differentRequest =
            new PaymentCreateRequest(PaymentMethod.CASH, new BigDecimal("3.0000"), "till-1");
        String originalHash = hasher.hashPayment(44L, originalRequest);
        Payment existing = new Payment(
            actor(), PaymentMethod.CASH, new BigDecimal("2.0000"), "till-1", KEY, originalHash
        );
        when(paymentRepository.findDetailedByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        assertThrows(DuplicateResourceException.class,
            () -> service.recordPayment(44L, differentRequest, KEY));

        verify(commandWorker, never()).recordPayment(
            44L, differentRequest, KEY, hasher.hashPayment(44L, differentRequest)
        );
    }

    @Test
    void retrievesInvoiceFromPersistedSaleSnapshots() {
        Sale existing = sale("INV-000042", "sale-hash");
        when(saleRepository.findDetailedById(44L)).thenReturn(Optional.of(existing));

        var invoice = service.getInvoice(44L);

        assertEquals("INV-000042", invoice.invoiceNumber());
        assertEquals("USD", invoice.currencyCode());
        assertEquals(BigDecimal.ONE.setScale(4), invoice.totalAmount());
        verify(saleRepository).findDetailedById(44L);
    }

    private SaleCreateRequest request(String quantity) {
        return new SaleCreateRequest(null, List.of(new SaleItemRequest(
            7L, new BigDecimal(quantity), BigDecimal.ZERO.setScale(4)
        )), null, null);
    }

    private Sale sale(String invoiceNumber, String hash) {
        Sale sale = new Sale(null, actor(), invoiceNumber, KEY, hash,
            BigDecimal.ONE.setScale(4), BigDecimal.ZERO.setScale(4), BigDecimal.ZERO.setScale(4),
            BigDecimal.ONE.setScale(4), "USD", "SmartStock", null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(sale, "id", 44L);
        return sale;
    }

    private User actor() {
        User actor = new User("cashier", "cashier@example.test", "hash", "Casey", "Cashier");
        ReflectionTestUtils.setField(actor, "id", 41L);
        return actor;
    }
}