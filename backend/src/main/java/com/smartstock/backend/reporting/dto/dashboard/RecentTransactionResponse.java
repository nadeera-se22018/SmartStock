package com.smartstock.backend.reporting.dto.dashboard;

import java.math.BigDecimal;
import java.time.Instant;

public record RecentTransactionResponse(
    String transactionType,
    Long referenceId,
    String referenceNumber,
    BigDecimal amount,
    String status,
    String actorUsername,
    Instant occurredAt
) {
}
