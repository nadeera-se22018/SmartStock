package com.smartstock.backend.sales.controller;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.sales.dto.InvoiceResponse;
import com.smartstock.backend.sales.dto.PaymentCommandResult;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.PaymentResponse;
import com.smartstock.backend.sales.dto.SaleCommandResult;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.dto.SaleSearchCriteria;
import com.smartstock.backend.sales.entity.PaymentStatus;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.service.SaleService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import java.time.Instant;

@RestController
@RequestMapping("/api/sales")
public class SaleController {
    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public ResponseEntity<SaleResponse> create(
        @Valid @RequestBody SaleCreateRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        SaleCommandResult result = saleService.create(request, idempotencyKey);
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
            .location(URI.create("/api/sales/" + result.sale().id()))
            .body(result.sale());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public PageResponse<SaleResponse> search(
        @RequestParam(required = false) Long customerId,
        @RequestParam(required = false) Long cashierId,
        @RequestParam(required = false) SaleStatus status,
        @RequestParam(required = false) PaymentStatus paymentStatus,
        @RequestParam(required = false) Instant from,
        @RequestParam(required = false) Instant to,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "saleDate,desc") String sort
    ) {
        return saleService.search(new SaleSearchCriteria(
            customerId, cashierId, status, paymentStatus, from, to, page, size, sort
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public SaleResponse getById(@PathVariable Long id) {
        return saleService.getById(id);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public ResponseEntity<PaymentResponse> recordPayment(
        @PathVariable Long id,
        @Valid @RequestBody PaymentCreateRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        PaymentCommandResult result = saleService.recordPayment(id, request, idempotencyKey);
        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(result.payment());
    }

    @GetMapping("/{id}/invoice")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public InvoiceResponse getInvoice(@PathVariable Long id) {
        return saleService.getInvoice(id);
    }

    @GetMapping(value = "/{id}/invoice.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SALES_STAFF')")
    public ResponseEntity<byte[]> getInvoicePdf(@PathVariable Long id) {
        InvoiceResponse invoice = saleService.getInvoice(id);
        byte[] content = saleService.renderInvoicePdf(id);
        String filename = invoice.invoiceNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
            .body(content);
    }
}