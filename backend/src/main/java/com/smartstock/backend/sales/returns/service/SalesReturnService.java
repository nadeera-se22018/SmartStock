package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.returns.dto.RefundCommandResult;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.RefundResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnResponse;

public interface SalesReturnService {
    SalesReturnCommandResult createReturn(Long saleId, SalesReturnCreateRequest request, String idempotencyKey);

    RefundCommandResult recordRefund(
        Long saleId, Long returnId, RefundCreateRequest request, String idempotencyKey
    );

    SalesReturnResponse getReturn(Long saleId, Long returnId);

    PageResponse<SalesReturnResponse> getReturns(Long saleId, int page, int size, String sort);

    PageResponse<RefundResponse> getRefunds(Long saleId, Long returnId, int page, int size);
}