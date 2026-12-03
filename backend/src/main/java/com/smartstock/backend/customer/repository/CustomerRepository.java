package com.smartstock.backend.customer.repository;

import com.smartstock.backend.customer.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {
    boolean existsByNormalizedEmail(String normalizedEmail);

    boolean existsByNormalizedEmailAndIdNot(String normalizedEmail, Long id);

    boolean existsByNormalizedPhone(String normalizedPhone);

    boolean existsByNormalizedPhoneAndIdNot(String normalizedPhone, Long id);
}