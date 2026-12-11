package com.smartstock.backend.sales.returns.mapper;

import com.smartstock.backend.sales.returns.dto.RefundResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnResponse;
import com.smartstock.backend.sales.returns.entity.Refund;
import com.smartstock.backend.sales.returns.entity.SalesReturn;
import com.smartstock.backend.sales.returns.entity.SalesReturnItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class SalesReturnMapper {
    public SalesReturnResponse toResponse(SalesReturn salesReturn, BigDecimal refundedAmount) {
        return new SalesReturnResponse(
            salesReturn.getId(),
            salesReturn.getReturnNumber(),
            salesReturn.getSale().getId(),
            salesReturn.getSale().getInvoiceNumber(),
            salesReturn.getStatus(),
            salesReturn.getReason(),
            salesReturn.getProcessedBy().getId(),
            salesReturn.getProcessedBy().getUsername(),
            salesReturn.getReturnValueAmount(),
            refundedAmount,
            salesReturn.getReturnedAt(),
            salesReturn.getItems().stream().map(this::toItemResponse).toList()
        );
    }

    public RefundResponse toResponse(Refund refund) {
        return new RefundResponse(
            refund.getId(),
            refund.getRefundNumber(),
            refund.getSalesReturn().getId(),
            refund.getSalesReturn().getReturnNumber(),
            refund.getPaymentMethod(),
            refund.getAmount(),
            refund.getReferenceNumber(),
            refund.getProcessedBy().getId(),
            refund.getProcessedBy().getUsername(),
            refund.getRefundedAt()
        );
    }

    private SalesReturnItemResponse toItemResponse(SalesReturnItem item) {
        return new SalesReturnItemResponse(
            item.getSaleItem().getId(),
            item.getProduct().getId(),
            item.getSaleItem().getProductSkuSnapshot(),
            item.getSaleItem().getProductNameSnapshot(),
            item.getSaleItem().getQuantity(),
            item.getPreviouslyReturnedQuantity(),
            item.getQuantity(),
            item.getDisposition(),
            item.getReturnValueAmount()
        );
    }
}