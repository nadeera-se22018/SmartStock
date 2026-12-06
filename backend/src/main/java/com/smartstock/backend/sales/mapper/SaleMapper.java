package com.smartstock.backend.sales.mapper;

import com.smartstock.backend.sales.dto.InvoiceBusinessResponse;
import com.smartstock.backend.sales.dto.InvoiceCustomerResponse;
import com.smartstock.backend.sales.dto.InvoiceLineResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import com.smartstock.backend.sales.dto.PaymentResponse;
import com.smartstock.backend.sales.dto.SaleItemResponse;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.entity.Payment;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleItem;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Comparator;

@Component
public class SaleMapper {
    public SaleResponse toResponse(Sale sale) {
        List<SaleItemResponse> items = sale.getItems().stream().map(this::toItemResponse).toList();
        List<PaymentResponse> payments = sale.getPayments().stream()
            .sorted(Comparator.comparing(Payment::getPaidAt).thenComparing(Payment::getId))
            .map(this::toPaymentResponse).toList();
        return new SaleResponse(
            sale.getId(), sale.getInvoiceNumber(), sale.getStatus(), sale.getPaymentStatus(), sale.getSaleDate(),
            sale.getCustomer() == null ? null : sale.getCustomer().getId(), sale.getCustomerNameSnapshot(),
            sale.getCashier().getId(), displayName(sale), sale.getCurrencyCode(), sale.getSubtotal(),
            sale.getDiscountAmount(), sale.getTaxAmount(), sale.getTotalAmount(), sale.getAmountPaid(),
            sale.getTotalAmount().subtract(sale.getAmountPaid()), sale.getNotes(), items, payments,
            sale.getCreatedAt(), sale.getUpdatedAt()
        );
    }

    public PaymentResponse toPaymentResponse(Payment payment) {
        Long actorId = payment.getRecordedBy() == null ? null : payment.getRecordedBy().getId();
        String actorName = payment.getRecordedBy() == null ? null : payment.getRecordedBy().getUsername();
        return new PaymentResponse(
            payment.getId(), payment.getSale().getId(), payment.getPaymentMethod(), payment.getAmount(),
            payment.getPaidAt(), payment.getReferenceNumber(), actorId, actorName
        );
    }

    public InvoiceResponse toInvoice(Sale sale) {
        List<InvoiceLineResponse> lines = sale.getItems().stream().map(item -> new InvoiceLineResponse(
            item.getProductSkuSnapshot(), item.getProductNameSnapshot(), item.getQuantity(), item.getUnitPrice(),
            item.getDiscountRate(), item.getDiscountAmount(), item.getTaxRate(), item.getTaxAmount(), item.getLineTotal()
        )).toList();
        InvoiceCustomerResponse customer = sale.getCustomerNameSnapshot() == null ? null
            : new InvoiceCustomerResponse(
                sale.getCustomerNameSnapshot(), sale.getCustomerEmailSnapshot(), sale.getCustomerAddressSnapshot()
            );
        return new InvoiceResponse(
            sale.getInvoiceNumber(), sale.getSaleDate(), sale.getCurrencyCode(),
            new InvoiceBusinessResponse(sale.getBusinessNameSnapshot(), sale.getBusinessAddressSnapshot(),
                sale.getBusinessPhoneSnapshot(), sale.getBusinessEmailSnapshot()),
            customer, lines, sale.getSubtotal(), sale.getDiscountAmount(), sale.getTaxAmount(), sale.getTotalAmount(),
            sale.getAmountPaid(), sale.getTotalAmount().subtract(sale.getAmountPaid()),
            sale.getPayments().stream().sorted(Comparator.comparing(Payment::getPaidAt).thenComparing(Payment::getId))
                .map(this::toPaymentResponse).toList()
        );
    }

    private SaleItemResponse toItemResponse(SaleItem item) {
        return new SaleItemResponse(
            item.getId(), item.getProduct().getId(), item.getProductSkuSnapshot(), item.getProductNameSnapshot(),
            item.getQuantity(), item.getUnitPrice(), item.getCostPrice(), item.getDiscountRate(),
            item.getDiscountAmount(), item.getTaxRate(), item.getTaxAmount(), item.getLineSubtotal(), item.getLineTotal()
        );
    }

    private String displayName(Sale sale) {
        String first = sale.getCashier().getFirstName();
        String last = sale.getCashier().getLastName();
        String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
        return name.isEmpty() ? sale.getCashier().getUsername() : name;
    }
}