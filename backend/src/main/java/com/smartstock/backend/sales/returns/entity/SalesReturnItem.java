package com.smartstock.backend.sales.returns.entity;

import com.smartstock.backend.product.entity.Product;
import com.smartstock.backend.sales.entity.SaleItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "sales_return_items")
public class SalesReturnItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_return_id", nullable = false)
    private SalesReturn salesReturn;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_item_id", nullable = false)
    private SaleItem saleItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "previously_returned_quantity", nullable = false, precision = 19, scale = 4)
    private BigDecimal previouslyReturnedQuantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReturnDisposition disposition;

    @Column(name = "return_value_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal returnValueAmount;

    protected SalesReturnItem() {
    }

    public SalesReturnItem(
        SaleItem saleItem,
        BigDecimal quantity,
        BigDecimal previouslyReturnedQuantity,
        ReturnDisposition disposition,
        BigDecimal returnValueAmount
    ) {
        this.saleItem = saleItem;
        this.product = saleItem.getProduct();
        this.quantity = quantity;
        this.previouslyReturnedQuantity = previouslyReturnedQuantity;
        this.disposition = disposition;
        this.returnValueAmount = returnValueAmount;
    }

    void attachTo(SalesReturn salesReturn) { this.salesReturn = salesReturn; }
    public Long getId() { return id; }
    public SalesReturn getSalesReturn() { return salesReturn; }
    public SaleItem getSaleItem() { return saleItem; }
    public Product getProduct() { return product; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getPreviouslyReturnedQuantity() { return previouslyReturnedQuantity; }
    public ReturnDisposition getDisposition() { return disposition; }
    public BigDecimal getReturnValueAmount() { return returnValueAmount; }
}
