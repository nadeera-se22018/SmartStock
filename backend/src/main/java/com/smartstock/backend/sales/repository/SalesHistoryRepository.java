package com.smartstock.backend.sales.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface SalesHistoryRepository extends Repository<com.smartstock.backend.sales.entity.Sale, Long> {
    @Query(value = """
        select s.id as saleId, s.invoiceNumber as invoiceNumber, s.saleDate as saleDate,
            s.status as status, s.totalAmount as totalAmount
        from Sale s
        where s.customer.id = :customerId and s.status <> com.smartstock.backend.sales.entity.SaleStatus.CANCELLED
        """,
        countQuery = """
        select count(s.id) from Sale s
        where s.customer.id = :customerId and s.status <> com.smartstock.backend.sales.entity.SaleStatus.CANCELLED
        """)
    Page<SalesHistoryProjection> findCustomerHistory(@Param("customerId") Long customerId, Pageable pageable);
}