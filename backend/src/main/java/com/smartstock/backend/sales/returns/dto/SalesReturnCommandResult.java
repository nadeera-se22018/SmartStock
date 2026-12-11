package com.smartstock.backend.sales.returns.dto;

public record SalesReturnCommandResult(SalesReturnResponse salesReturn, boolean replayed) {
}