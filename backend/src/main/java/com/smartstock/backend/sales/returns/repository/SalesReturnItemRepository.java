package com.smartstock.backend.sales.returns.repository;

import com.smartstock.backend.sales.returns.entity.SalesReturnItem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface SalesReturnItemRepository extends Repository<SalesReturnItem, Long> {
    @Query("""
        select coalesce(sum(i.quantity), 0) from SalesReturnItem i
        where i.saleItem.id = :saleItemId
            and i.salesReturn.status = com.smartstock.backend.sales.returns.entity.SalesReturnStatus.COMPLETED
        """)
    BigDecimal sumCompletedQuantityBySaleItemId(@Param("saleItemId") Long saleItemId);

    @Query("""
        select coalesce(sum(i.returnValueAmount), 0) from SalesReturnItem i
        where i.saleItem.id = :saleItemId
            and i.salesReturn.status = com.smartstock.backend.sales.returns.entity.SalesReturnStatus.COMPLETED
        """)
    BigDecimal sumCompletedReturnValueBySaleItemId(@Param("saleItemId") Long saleItemId);
}