package com.smartstock.backend.sales.returns.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.sales.returns.dto.RefundCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnCreateRequest;
import com.smartstock.backend.sales.returns.dto.SalesReturnItemRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class SalesReturnRequestHasher {
    public String normalizeKey(String key) {
        if (key == null || key.trim().length() < 36 || key.trim().length() > 128) {
            throw new InvalidRequestException("Idempotency-Key must contain between 36 and 128 characters.");
        }
        return key.trim();
    }

    public String hashReturn(Long saleId, SalesReturnCreateRequest request) {
        StringBuilder canonical = new StringBuilder();
        append(canonical, saleId.toString());
        append(canonical, request.reason().trim());
        request.items().stream().sorted(java.util.Comparator.comparing(SalesReturnItemRequest::saleItemId))
            .forEach(item -> {
                append(canonical, item.saleItemId().toString());
                append(canonical, item.quantity().stripTrailingZeros().toPlainString());
                append(canonical, item.disposition().name());
            });
        return sha256(canonical.toString());
    }

    public String hashRefund(Long returnId, RefundCreateRequest request) {
        String reference = request.referenceNumber() == null ? "" : request.referenceNumber().trim();
        StringBuilder canonical = new StringBuilder();
        append(canonical, returnId.toString());
        append(canonical, request.paymentMethod().name());
        append(canonical, request.amount().stripTrailingZeros().toPlainString());
        append(canonical, reference);
        return sha256(canonical.toString());
    }

    private void append(StringBuilder canonical, String value) {
        canonical.append(value.length()).append(':').append(value);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}