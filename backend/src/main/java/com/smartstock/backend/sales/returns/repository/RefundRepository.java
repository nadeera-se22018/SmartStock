package com.smartstock.backend.sales.returns.repository;

import com.smartstock.backend.sales.returns.entity.Refund;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface RefundRepository extends Repository<Refund, Long> {
    <S extends Refund> S saveAndFlush(S refund);

    @EntityGraph(attributePaths = {"salesReturn", "salesReturn.sale", "processedBy"})
    @Query("select r from Refund r where r.idempotencyKey = :key")
    Optional<Refund> findDetailedByIdempotencyKey(@Param("key") String key);

    @EntityGraph(attributePaths = {"salesReturn", "processedBy"})
    Page<Refund> findBySalesReturnIdOrderByRefundedAtDescIdDesc(Long salesReturnId, Pageable pageable);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.salesReturn.id = :returnId")
    BigDecimal sumAmountBySalesReturnId(@Param("returnId") Long returnId);
}