package com.smartstock.backend.sales.dto;

public record PaymentCommandResult(PaymentResponse payment, boolean replayed) {
}