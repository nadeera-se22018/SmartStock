package com.smartstock.backend.sales.repository;

import com.smartstock.backend.sales.entity.Payment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends Repository<Payment, Long> {
    <S extends Payment> S save(S payment);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {"recordedBy"})
    List<Payment> findBySaleIdOrderByPaidAtAscIdAsc(Long saleId);

    @Query("select p from Payment p join fetch p.recordedBy join fetch p.sale where p.idempotencyKey = :key")
    Optional<Payment> findDetailedByIdempotencyKey(@Param("key") String key);
}