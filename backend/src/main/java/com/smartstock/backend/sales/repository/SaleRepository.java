package com.smartstock.backend.sales.repository;

import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    Optional<Sale> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findLockedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer", "cashier", "items", "items.product", "payments", "payments.recordedBy"})
    @Query("select distinct s from Sale s where s.id = :id")
    Optional<Sale> findDetailedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer", "cashier", "items", "items.product", "payments", "payments.recordedBy"})
    @Query("select distinct s from Sale s where s.idempotencyKey = :key")
    Optional<Sale> findDetailedByIdempotencyKey(@Param("key") String key);

    @Query(value = """
        select s from Sale s
        where (:customerId is null or s.customer.id = :customerId)
            and (:cashierId is null or s.cashier.id = :cashierId)
            and (:status is null or s.status = :status)
            and (:paymentStatus is null or s.paymentStatus = :paymentStatus)
            and (:fromTime is null or s.saleDate >= :fromTime)
            and (:toTime is null or s.saleDate <= :toTime)
        """,
        countQuery = """
        select count(s.id) from Sale s
        where (:customerId is null or s.customer.id = :customerId)
            and (:cashierId is null or s.cashier.id = :cashierId)
            and (:status is null or s.status = :status)
            and (:paymentStatus is null or s.paymentStatus = :paymentStatus)
            and (:fromTime is null or s.saleDate >= :fromTime)
            and (:toTime is null or s.saleDate <= :toTime)
        """)
    Page<Sale> search(
        @Param("customerId") Long customerId,
        @Param("cashierId") Long cashierId,
        @Param("status") SaleStatus status,
        @Param("paymentStatus") PaymentStatus paymentStatus,
        @Param("fromTime") Instant from,
        @Param("toTime") Instant to,
        Pageable pageable
    );
}