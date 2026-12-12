package com.smartstock.backend.kafka.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record GoodsReceivedEvent(
    Long goodsReceiptId,
    String receiptNumber,
    Long purchaseOrderId,
    String purchaseNumber,
    Long supplierId,
    Long receivedByUserId,
    String purchaseStatusAfterReceipt,
    Instant receivedAt,
    List<GoodsReceivedItemPayload> items
) {
    public record GoodsReceivedItemPayload(
        Long productId,
        BigDecimal quantity
    ) {
    }
}
