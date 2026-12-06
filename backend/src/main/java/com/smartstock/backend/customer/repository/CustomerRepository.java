package com.smartstock.backend.customer.repository;

import com.smartstock.backend.customer.entity.Customer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);

    boolean existsByNormalizedEmail(String normalizedEmail);

    boolean existsByNormalizedEmailAndIdNot(String normalizedEmail, Long id);

    boolean existsByNormalizedPhone(String normalizedPhone);

    boolean existsByNormalizedPhoneAndIdNot(String normalizedPhone, Long id);
}