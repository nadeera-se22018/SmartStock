package com.smartstock.backend.sales.service;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import com.smartstock.backend.sales.dto.PaymentCommandResult;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.SaleCommandResult;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.dto.SaleSearchCriteria;

public interface SaleService {
    SaleCommandResult create(SaleCreateRequest request, String idempotencyKey);

    SaleResponse getById(Long id);

    PageResponse<SaleResponse> search(SaleSearchCriteria criteria);

    PaymentCommandResult recordPayment(Long saleId, PaymentCreateRequest request, String idempotencyKey);

    InvoiceResponse getInvoice(Long saleId);

    byte[] renderInvoicePdf(Long saleId);
}