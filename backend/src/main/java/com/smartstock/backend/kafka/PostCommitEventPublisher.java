package com.smartstock.backend.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

@Component
public class PostCommitEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(PostCommitEventPublisher.class);
    private static final PostCommitEventPublisher NOOP =
        new PostCommitEventPublisher((KafkaTemplate<String, String>) null, null, false);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final boolean enabled;

    @Autowired
    public PostCommitEventPublisher(
        ObjectProvider<KafkaTemplate<String, String>> kafkaTemplateProvider,
        JsonMapper jsonMapper,
        @Value("${smartstock.kafka.enabled:true}") boolean enabled
    ) {
        this(kafkaTemplateProvider.getIfAvailable(), jsonMapper, enabled);
    }

    public PostCommitEventPublisher(
        KafkaTemplate<String, String> kafkaTemplate,
        JsonMapper jsonMapper,
        boolean enabled
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.enabled = enabled;
    }

    public static PostCommitEventPublisher noop() {
        return NOOP;
    }

    public void publish(String topic, String key, DomainEventEnvelope<?> envelope) {
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(envelope, "envelope must not be null");
        if (!enabled || kafkaTemplate == null || jsonMapper == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendNow(topic, key, envelope);
                }
            });
        } else {
            sendNow(topic, key, envelope);
        }
    }

    private void sendNow(String topic, String key, DomainEventEnvelope<?> envelope) {
        String serialized;
        try {
            serialized = jsonMapper.writeValueAsString(envelope);
        } catch (JacksonException exception) {
            log.error(
                "Failed to serialize domain event {} for topic {} (aggregate={}#{}).",
                envelope.eventId(), topic, envelope.aggregateType(), envelope.aggregateId(), exception
            );
            return;
        }

        try {
            CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topic, key, serialized);
            if (future != null) {
                future.whenComplete((result, throwable) -> {
                    if (throwable != null) {
                        log.error(
                            "Failed to publish domain event {} to Kafka topic {} with key {}.",
                            envelope.eventId(), topic, key, throwable
                        );
                    }
                });
            }
        } catch (RuntimeException exception) {
            log.error(
                "Unexpected error dispatching domain event {} to Kafka topic {} with key {}.",
                envelope.eventId(), topic, key, exception
            );
        }
    }
}
