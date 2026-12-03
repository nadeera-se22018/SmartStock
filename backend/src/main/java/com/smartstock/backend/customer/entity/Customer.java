package com.smartstock.backend.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "customers", indexes = {
    @Index(name = "idx_customers_name", columnList = "name"),
    @Index(name = "idx_customers_phone", columnList = "phone"),
    @Index(name = "idx_customers_active", columnList = "is_active"),
    @Index(name = "uk_customers_normalized_email", columnList = "normalized_email", unique = true),
    @Index(name = "uk_customers_normalized_phone", columnList = "normalized_phone", unique = true)
})
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(name = "normalized_email", length = 255)
    private String normalizedEmail;

    @Column(length = 50)
    private String phone;

    @Column(name = "normalized_phone", length = 15)
    private String normalizedPhone;

    @Column(length = 500)
    private String address;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    protected Customer() {
    }

    public Customer(String name, String email, String normalizedEmail, String phone,
                    String normalizedPhone, String address) {
        this.name = name;
        this.email = email;
        this.normalizedEmail = normalizedEmail;
        this.phone = phone;
        this.normalizedPhone = normalizedPhone;
        this.address = address;
    }

    public void updateDetails(String name, String email, String normalizedEmail, String phone,
                              String normalizedPhone, String address) {
        this.name = name;
        this.email = email;
        this.normalizedEmail = normalizedEmail;
        this.phone = phone;
        this.normalizedPhone = normalizedPhone;
        this.address = address;
    }

    public void deactivate() {
        active = false;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getNormalizedEmail() {
        return normalizedEmail;
    }

    public String getPhone() {
        return phone;
    }

    public String getNormalizedPhone() {
        return normalizedPhone;
    }

    public String getAddress() {
        return address;
    }

    public boolean isActive() {
        return active;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}