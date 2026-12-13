package com.smartstock.backend.kafka;

public final class SmartStockTopics {
    public static final String SALES_CREATED = "smartstock.sales.created";
    public static final String INVENTORY_UPDATED = "smartstock.inventory.updated";
    public static final String INVENTORY_LOW_STOCK = "smartstock.inventory.low-stock";
    public static final String PURCHASING_GOODS_RECEIVED = "smartstock.purchasing.goods-received";
    public static final String SALES_RETURN_REFUNDED = "smartstock.sales.return-refunded";
    public static final String DLQ_SUFFIX = ".dlq";

    private SmartStockTopics() {
    }

    public static String dlqTopic(String topic) {
        return topic + DLQ_SUFFIX;
    }
}
