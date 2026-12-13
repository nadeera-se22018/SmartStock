package com.smartstock.backend.kafka;

import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConsumerConfig {

    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(
        KafkaTemplate<String, String> kafkaTemplate
    ) {
        return new DeadLetterPublishingRecoverer(
            kafkaTemplate,
            (record, exception) -> new TopicPartition(SmartStockTopics.dlqTopic(record.topic()), record.partition())
        );
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
        DeadLetterPublishingRecoverer deadLetterPublishingRecoverer,
        @Value("${smartstock.kafka.consumer.retry.backoff-ms:1000}") long backoffMs,
        @Value("${smartstock.kafka.consumer.retry.max-attempts:3}") long maxAttempts
    ) {
        long maxRetries = Math.max(0L, maxAttempts - 1L);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
            deadLetterPublishingRecoverer,
            new FixedBackOff(Math.max(0L, backoffMs), maxRetries)
        );
        errorHandler.addNotRetryableExceptions(IllegalArgumentException.class);
        return errorHandler;
    }
}
