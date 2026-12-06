package com.smartstock.backend.sales.service;

import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleItemRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Component
public class SaleRequestHasher {
    public String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new InvalidRequestException("The Idempotency-Key header is required.");
        }
        String normalized = key.trim();
        if (normalized.length() < 36 || normalized.length() > 128) {
            throw new InvalidRequestException("The Idempotency-Key header must contain 36 to 128 characters.");
        }
        return normalized;
    }

    public String hashSale(SaleCreateRequest request) {
        StringBuilder canonical = new StringBuilder();
        canonical.append(request.customerId()).append('\n')
            .append(normalizeText(request.notes())).append('\n');
        request.items().stream().sorted(java.util.Comparator.comparing(SaleItemRequest::productId))
            .forEach(item -> canonical.append(item.productId()).append('|')
                .append(item.quantity().stripTrailingZeros().toPlainString()).append('|')
                .append(item.discountRate() == null ? "0" : item.discountRate().stripTrailingZeros().toPlainString())
                .append('\n'));
        List<PaymentCreateRequest> payments = request.payments() == null ? List.of() : request.payments();
        payments.forEach(payment -> canonical.append(payment.paymentMethod()).append('|')
            .append(payment.amount().stripTrailingZeros().toPlainString()).append('|')
            .append(normalizeText(payment.referenceNumber())).append('\n'));
        return digest(canonical.toString());
    }

    public String hashPayment(Long saleId, PaymentCreateRequest request) {
        return digest(saleId + "\n" + request.paymentMethod() + "\n"
            + request.amount().stripTrailingZeros().toPlainString() + "\n"
            + normalizeText(request.referenceNumber()));
    }

    private String normalizeText(String value) {
        return value == null || value.isBlank() ? "" : value.trim();
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}