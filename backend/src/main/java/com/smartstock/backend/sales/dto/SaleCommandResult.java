package com.smartstock.backend.sales.dto;

public record SaleCommandResult(SaleResponse sale, boolean replayed) {
}