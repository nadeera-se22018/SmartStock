package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.KafkaConsumerConfig;
import com.smartstock.backend.kafka.SmartStockTopics;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.ListenerExecutionFailedException;
import org.springframework.kafka.listener.MessageListenerContainer;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaErrorHandlerAndDlqTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @SuppressWarnings("unchecked")
    void retriesTransientErrorsWithBackoffThenPublishesToTopicDlq() {
        KafkaConsumerConfig config = new KafkaConsumerConfig();
        DeadLetterPublishingRecoverer recoverer = config.deadLetterPublishingRecoverer(kafkaTemplate);
        DefaultErrorHandler errorHandler = config.kafkaErrorHandler(recoverer, 0L, 3L);

        when(kafkaTemplate.send(any(ProducerRecord.class)))
            .thenReturn(CompletableFuture.completedFuture(null));

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
            SmartStockTopics.INVENTORY_LOW_STOCK, 2, 42L, "7", "{\"eventId\":\"evt-fail\"}"
        );
        Consumer<?, ?> consumer = mock(Consumer.class);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        Exception transientFailure = new ListenerExecutionFailedException(
            "transient db failure", new IllegalStateException("temporary deadlock")
        );

        assertFalse(errorHandler.handleOne(transientFailure, record, consumer, container));
        verify(kafkaTemplate, never()).send(any(ProducerRecord.class));

        assertFalse(errorHandler.handleOne(transientFailure, record, consumer, container));
        verify(kafkaTemplate, never()).send(any(ProducerRecord.class));

        assertTrue(errorHandler.handleOne(transientFailure, record, consumer, container));
        ArgumentCaptor<ProducerRecord<String, String>> dlqCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(dlqCaptor.capture());

        ProducerRecord<String, String> dlqRecord = dlqCaptor.getValue();
        assertEquals(SmartStockTopics.INVENTORY_LOW_STOCK + ".dlq", dlqRecord.topic());
        assertEquals("7", dlqRecord.key());
        assertEquals("{\"eventId\":\"evt-fail\"}", dlqRecord.value());
    }

    @Test
    @SuppressWarnings("unchecked")
    void routesNonRetryableIllegalArgumentImmediatelyToTopicDlq() {
        KafkaConsumerConfig config = new KafkaConsumerConfig();
        DeadLetterPublishingRecoverer recoverer = config.deadLetterPublishingRecoverer(kafkaTemplate);
        DefaultErrorHandler errorHandler = config.kafkaErrorHandler(recoverer, 0L, 3L);

        when(kafkaTemplate.send(any(ProducerRecord.class)))
            .thenReturn(CompletableFuture.completedFuture(null));

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
            SmartStockTopics.SALES_CREATED, 1, 99L, "44", "malformed-json"
        );
        Consumer<?, ?> consumer = mock(Consumer.class);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        Exception poisonPill = new ListenerExecutionFailedException(
            "bad payload", new IllegalArgumentException("Failed to deserialize")
        );

        assertTrue(errorHandler.handleOne(poisonPill, record, consumer, container));

        ArgumentCaptor<ProducerRecord<String, String>> dlqCaptor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(dlqCaptor.capture());
        ProducerRecord<String, String> dlqRecord = dlqCaptor.getValue();
        assertEquals(SmartStockTopics.SALES_CREATED + ".dlq", dlqRecord.topic());
        assertEquals("44", dlqRecord.key());
        assertEquals("malformed-json", dlqRecord.value());
    }
}
