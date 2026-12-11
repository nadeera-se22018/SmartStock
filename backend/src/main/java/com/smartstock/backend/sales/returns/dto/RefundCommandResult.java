package com.smartstock.backend.sales.returns.dto;

public record RefundCommandResult(RefundResponse refund, boolean replayed) {
}