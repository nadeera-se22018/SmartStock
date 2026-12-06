package com.smartstock.backend.sales.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Locale;

@Entity
@Table(name = "business_settings")
public class BusinessSettings {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_name", nullable = false, length = 180)
    private String businessName;

    @Column(length = 500)
    private String address;

    @Column(length = 50)
    private String phone;

    @Column(length = 180)
    private String email;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "tax_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal taxRate;

    @Column(name = "invoice_prefix", nullable = false, length = 20)
    private String invoicePrefix;

    @Column(name = "next_invoice_number", nullable = false)
    private Long nextInvoiceNumber;

    protected BusinessSettings() {
    }

    public BusinessSettings(String businessName, String currencyCode, BigDecimal taxRate,
                            String invoicePrefix, Long nextInvoiceNumber) {
        this.businessName = businessName;
        this.currencyCode = currencyCode;
        this.taxRate = taxRate;
        this.invoicePrefix = invoicePrefix;
        this.nextInvoiceNumber = nextInvoiceNumber;
    }

    public Long getId() { return id; }
    public String getBusinessName() { return businessName; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getCurrencyCode() { return currencyCode; }
    public BigDecimal getTaxRate() { return taxRate; }
    public String getInvoicePrefix() { return invoicePrefix; }
    public Long getNextInvoiceNumber() { return nextInvoiceNumber; }

    public String allocateInvoiceNumber() {
        String number = invoicePrefix + "-" + String.format(Locale.ROOT, "%06d", nextInvoiceNumber);
        nextInvoiceNumber++;
        return number;
    }
}