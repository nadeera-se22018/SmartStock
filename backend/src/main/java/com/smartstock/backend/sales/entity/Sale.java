package com.smartstock.backend.sales.entity;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.customer.entity.Customer;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "sales", indexes = {
    @Index(name = "idx_sales_customer_date", columnList = "customer_id,sale_date"),
    @Index(name = "idx_sales_cashier_date", columnList = "cashier_id,sale_date"),
    @Index(name = "idx_sales_status_date", columnList = "status,sale_date")
})
public class Sale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cashier_id", nullable = false)
    private User cashier;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 50)
    private String invoiceNumber;

    @Column(name = "idempotency_key", unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SaleStatus status = SaleStatus.COMPLETED;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 32)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;

    @Column(name = "sale_date", nullable = false, updatable = false)
    private Instant saleDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount;

    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalAmount;

    @Column(name = "amount_paid", nullable = false, precision = 19, scale = 4)
    private BigDecimal amountPaid = BigDecimal.ZERO.setScale(4);

    @Column(name = "amount_returned", nullable = false, precision = 19, scale = 4)
    private BigDecimal amountReturned = BigDecimal.ZERO.setScale(4);

    @Column(name = "amount_refunded", nullable = false, precision = 19, scale = 4)
    private BigDecimal amountRefunded = BigDecimal.ZERO.setScale(4);

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "business_name_snapshot", nullable = false, length = 180)
    private String businessNameSnapshot;

    @Column(name = "business_address_snapshot", length = 500)
    private String businessAddressSnapshot;

    @Column(name = "business_phone_snapshot", length = 50)
    private String businessPhoneSnapshot;

    @Column(name = "business_email_snapshot", length = 180)
    private String businessEmailSnapshot;

    @Column(name = "customer_name_snapshot", length = 180)
    private String customerNameSnapshot;

    @Column(name = "customer_email_snapshot", length = 255)
    private String customerEmailSnapshot;

    @Column(name = "customer_address_snapshot", length = 500)
    private String customerAddressSnapshot;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Payment> payments = new LinkedHashSet<>();

    protected Sale() {
    }

    public Sale(Customer customer, User cashier, String invoiceNumber, String idempotencyKey, String requestHash,
                BigDecimal subtotal, BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal totalAmount,
                String currencyCode, String businessNameSnapshot, String businessAddressSnapshot,
                String businessPhoneSnapshot, String businessEmailSnapshot, String customerNameSnapshot,
                String customerEmailSnapshot, String customerAddressSnapshot, String notes) {
        this.customer = customer;
        this.cashier = cashier;
        this.invoiceNumber = invoiceNumber;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.subtotal = subtotal;
        this.discountAmount = discountAmount;
        this.taxAmount = taxAmount;
        this.totalAmount = totalAmount;
        this.currencyCode = currencyCode;
        this.businessNameSnapshot = businessNameSnapshot;
        this.businessAddressSnapshot = businessAddressSnapshot;
        this.businessPhoneSnapshot = businessPhoneSnapshot;
        this.businessEmailSnapshot = businessEmailSnapshot;
        this.customerNameSnapshot = customerNameSnapshot;
        this.customerEmailSnapshot = customerEmailSnapshot;
        this.customerAddressSnapshot = customerAddressSnapshot;
        this.notes = notes;
        this.saleDate = Instant.now();
        this.createdAt = saleDate;
        this.updatedAt = saleDate;
    }

    public void addItem(SaleItem item) {
        item.attachTo(this);
        items.add(item);
    }

    public void addPayment(Payment payment) {
        payment.attachTo(this);
        payments.add(payment);
    }

    public void recordAmountPaid(BigDecimal amount) {
        this.amountPaid = amount;
        this.updatedAt = Instant.now();
        refreshPaymentStatus();
    }

    private void refreshPaymentStatus() {
        BigDecimal netCollected = amountPaid.subtract(amountRefunded);
        if (netCollected.compareTo(BigDecimal.ZERO) <= 0) {
            paymentStatus = PaymentStatus.UNPAID;
        } else if (getAmountDue().compareTo(BigDecimal.ZERO) == 0) {
            paymentStatus = PaymentStatus.PAID;
        } else {
            paymentStatus = PaymentStatus.PARTIALLY_PAID;
        }
    }

    public void recordReturn(BigDecimal amount, boolean fullyReturned) {
        amountReturned = amountReturned.add(amount);
        status = fullyReturned ? SaleStatus.RETURNED : SaleStatus.PARTIALLY_RETURNED;
        updatedAt = Instant.now();
        refreshPaymentStatus();
    }

    public void recordRefund(BigDecimal amount) {
        amountRefunded = amountRefunded.add(amount);
        updatedAt = Instant.now();
        refreshPaymentStatus();
    }

    public BigDecimal getAmountDue() {
        BigDecimal due = totalAmount.subtract(amountReturned).subtract(amountPaid).add(amountRefunded);
        return due.max(BigDecimal.ZERO.setScale(4));
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public User getCashier() { return cashier; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public SaleStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getSaleDate() { return saleDate; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public BigDecimal getAmountReturned() { return amountReturned; }
    public BigDecimal getAmountRefunded() { return amountRefunded; }
    public String getCurrencyCode() { return currencyCode; }
    public String getBusinessNameSnapshot() { return businessNameSnapshot; }
    public String getBusinessAddressSnapshot() { return businessAddressSnapshot; }
    public String getBusinessPhoneSnapshot() { return businessPhoneSnapshot; }
    public String getBusinessEmailSnapshot() { return businessEmailSnapshot; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public String getCustomerEmailSnapshot() { return customerEmailSnapshot; }
    public String getCustomerAddressSnapshot() { return customerAddressSnapshot; }
    public String getNotes() { return notes; }
    public List<SaleItem> getItems() { return items; }
    public Set<Payment> getPayments() { return payments; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}