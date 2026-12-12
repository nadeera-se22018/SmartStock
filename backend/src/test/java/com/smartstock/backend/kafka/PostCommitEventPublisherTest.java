package com.smartstock.backend.kafka;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostCommitEventPublisherTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @AfterEach
    void cleanupSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void defersPublishUntilAfterCommitWhenTransactionSynchronizationIsActive() {
        PostCommitEventPublisher publisher = new PostCommitEventPublisher(kafkaTemplate, jsonMapper, true);
        DomainEventEnvelope<Map<String, Object>> envelope = DomainEventEnvelope.of(
            "SALE_CREATED",
            SmartStockTopics.SALES_CREATED,
            "SALE",
            "44",
            Map.of("saleId", 44L)
        );
        when(kafkaTemplate.send(eq(SmartStockTopics.SALES_CREATED), eq("44"), anyString()))
            .thenReturn(CompletableFuture.completedFuture(null));

        TransactionSynchronizationManager.initSynchronization();
        publisher.publish(SmartStockTopics.SALES_CREATED, "44", envelope);

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());

        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq(SmartStockTopics.SALES_CREATED), eq("44"), payloadCaptor.capture());
        String json = payloadCaptor.getValue();
        assertTrue(json.contains("\"eventType\":\"SALE_CREATED\""));
        assertTrue(json.contains("\"aggregateId\":\"44\""));
        assertTrue(json.contains("\"saleId\":44"));
    }

    @Test
    void doesNotPublishWhenTransactionRollsBack() {
        PostCommitEventPublisher publisher = new PostCommitEventPublisher(kafkaTemplate, jsonMapper, true);
        DomainEventEnvelope<Map<String, Object>> envelope = DomainEventEnvelope.of(
            "SALE_CREATED",
            SmartStockTopics.SALES_CREATED,
            "SALE",
            "45",
            Map.of("saleId", 45L)
        );

        TransactionSynchronizationManager.initSynchronization();
        publisher.publish(SmartStockTopics.SALES_CREATED, "45", envelope);

        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        }

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void publishesImmediatelyWhenNoTransactionSynchronizationIsActive() {
        PostCommitEventPublisher publisher = new PostCommitEventPublisher(kafkaTemplate, jsonMapper, true);
        DomainEventEnvelope<Map<String, Object>> envelope = DomainEventEnvelope.of(
            "INVENTORY_UPDATED",
            SmartStockTopics.INVENTORY_UPDATED,
            "PRODUCT",
            "7",
            Map.of("productId", 7L)
        );
        when(kafkaTemplate.send(eq(SmartStockTopics.INVENTORY_UPDATED), eq("7"), anyString()))
            .thenReturn(CompletableFuture.completedFuture(null));

        publisher.publish(SmartStockTopics.INVENTORY_UPDATED, "7", envelope);

        verify(kafkaTemplate).send(eq(SmartStockTopics.INVENTORY_UPDATED), eq("7"), anyString());
    }

    @Test
    void doesNotPublishWhenDisabledOrNoop() {
        PostCommitEventPublisher disabled = new PostCommitEventPublisher(kafkaTemplate, jsonMapper, false);
        DomainEventEnvelope<Map<String, Object>> envelope = DomainEventEnvelope.of(
            "GOODS_RECEIVED",
            SmartStockTopics.PURCHASING_GOODS_RECEIVED,
            "GOODS_RECEIPT",
            "9",
            Map.of("goodsReceiptId", 9L)
        );

        disabled.publish(SmartStockTopics.PURCHASING_GOODS_RECEIVED, "9", envelope);
        PostCommitEventPublisher.noop().publish(SmartStockTopics.PURCHASING_GOODS_RECEIVED, "9", envelope);

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void swallowsKafkaDispatchFailuresSoCommittedTransactionIsNotBroken() {
        PostCommitEventPublisher publisher = new PostCommitEventPublisher(kafkaTemplate, jsonMapper, true);
        DomainEventEnvelope<Map<String, Object>> envelope = DomainEventEnvelope.of(
            "SALES_RETURN_REFUNDED",
            SmartStockTopics.SALES_RETURN_REFUNDED,
            "SALES_RETURN_REFUND",
            "100",
            Map.of("refundId", 100L)
        );
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("broker down"));
        when(kafkaTemplate.send(eq(SmartStockTopics.SALES_RETURN_REFUNDED), eq("100"), anyString()))
            .thenReturn(failedFuture);

        assertDoesNotThrow(() -> publisher.publish(SmartStockTopics.SALES_RETURN_REFUNDED, "100", envelope));
        verify(kafkaTemplate).send(eq(SmartStockTopics.SALES_RETURN_REFUNDED), eq("100"), anyString());
    }
}
