package com.smartstock.backend.sales.returns.repository;

import com.smartstock.backend.sales.returns.entity.SalesReturn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SalesReturnRepository extends Repository<SalesReturn, Long> {
    <S extends SalesReturn> S saveAndFlush(S salesReturn);

    @EntityGraph(attributePaths = {"sale", "processedBy", "items", "items.saleItem", "items.product"})
    @Query("select distinct r from SalesReturn r where r.idempotencyKey = :key")
    Optional<SalesReturn> findDetailedByIdempotencyKey(@Param("key") String key);

    @EntityGraph(attributePaths = {"sale", "processedBy", "items", "items.saleItem", "items.product"})
    @Query("select distinct r from SalesReturn r where r.id = :id and r.sale.id = :saleId")
    Optional<SalesReturn> findDetailedByIdAndSaleId(@Param("id") Long id, @Param("saleId") Long saleId);

    Page<SalesReturn> findBySaleIdOrderByReturnedAtDescIdDesc(Long saleId, Pageable pageable);
}