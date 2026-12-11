package com.smartstock.backend.sales.returns.entity;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.sales.entity.Sale;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_returns")
public class SalesReturn {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "processed_by", nullable = false)
    private User processedBy;

    @Column(name = "return_number", nullable = false, unique = true, length = 50)
    private String returnNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SalesReturnStatus status = SalesReturnStatus.COMPLETED;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "return_value_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal returnValueAmount;

    @Column(name = "idempotency_key", unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", length = 64, columnDefinition = "CHAR(64)")
    private String requestHash;

    @Column(name = "returned_at", nullable = false, insertable = false, updatable = false)
    private Instant returnedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "salesReturn", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesReturnItem> items = new ArrayList<>();

    protected SalesReturn() {
    }

    public SalesReturn(
        Sale sale,
        User processedBy,
        String returnNumber,
        String reason,
        BigDecimal returnValueAmount,
        String idempotencyKey,
        String requestHash
    ) {
        this.sale = sale;
        this.processedBy = processedBy;
        this.returnNumber = returnNumber;
        this.reason = reason;
        this.returnValueAmount = returnValueAmount;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    public void addItem(SalesReturnItem item) {
        item.attachTo(this);
        items.add(item);
    }

    public Long getId() { return id; }
    public Sale getSale() { return sale; }
    public User getProcessedBy() { return processedBy; }
    public String getReturnNumber() { return returnNumber; }
    public SalesReturnStatus getStatus() { return status; }
    public String getReason() { return reason; }
    public BigDecimal getReturnValueAmount() { return returnValueAmount; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public Instant getReturnedAt() { return returnedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public List<SalesReturnItem> getItems() { return items; }
}
