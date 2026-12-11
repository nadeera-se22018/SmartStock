package com.smartstock.backend.sales.returns.controller;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.returns.dto.RefundCommandResult;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.RefundResponse;
import com.smartstock.backend.sales.returns.dto.SalesReturnCommandResult;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnResponse;
import com.smartstock.backend.sales.returns.service.SalesReturnService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/sales/{saleId}/returns")
public class SalesReturnController {
    private final SalesReturnService salesReturnService;

    public SalesReturnController(SalesReturnService salesReturnService) {
        this.salesReturnService = salesReturnService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public ResponseEntity<SalesReturnResponse> createReturn(
        @PathVariable Long saleId,
        @Valid @RequestBody SalesReturnCreateRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        SalesReturnCommandResult result = salesReturnService.createReturn(saleId, request, idempotencyKey);
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
            .location(URI.create("/api/sales/" + saleId + "/returns/" + result.salesReturn().id()))
            .body(result.salesReturn());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public PageResponse<SalesReturnResponse> getReturns(
        @PathVariable Long saleId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "returnedAt,desc") String sort
    ) {
        return salesReturnService.getReturns(saleId, page, size, sort);
    }

    @GetMapping("/{returnId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public SalesReturnResponse getReturn(@PathVariable Long saleId, @PathVariable Long returnId) {
        return salesReturnService.getReturn(saleId, returnId);
    }

    @PostMapping("/{returnId}/refunds")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public ResponseEntity<RefundResponse> recordRefund(
        @PathVariable Long saleId,
        @PathVariable Long returnId,
        @Valid @RequestBody RefundCreateRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        RefundCommandResult result = salesReturnService.recordRefund(saleId, returnId, request, idempotencyKey);
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
            .location(URI.create("/api/sales/" + saleId + "/returns/" + returnId + "/refunds/" + result.refund().id()))
            .body(result.refund());
    }

    @GetMapping("/{returnId}/refunds")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public PageResponse<RefundResponse> getRefunds(
        @PathVariable Long saleId,
        @PathVariable Long returnId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return salesReturnService.getRefunds(saleId, returnId, page, size);
    }
}