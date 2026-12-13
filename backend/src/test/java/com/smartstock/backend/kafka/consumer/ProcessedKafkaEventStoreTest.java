package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.SmartStockTopics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessedKafkaEventStoreTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void returnsTrueWhenEventIdIsNewlyInserted() {
        ProcessedKafkaEventStore store = new ProcessedKafkaEventStore(jdbcTemplate);
        when(jdbcTemplate.update(
            anyString(),
            eq("evt-100"),
            eq(SmartStockTopics.SALES_CREATED),
            eq("SALE_CREATED"),
            eq("smartstock-backend"),
            eq("44")
        )).thenReturn(1);

        boolean claimed = store.tryMarkProcessed(
            "evt-100", SmartStockTopics.SALES_CREATED, "SALE_CREATED", "smartstock-backend", "44"
        );

        assertTrue(claimed);
    }

    @Test
    void returnsFalseWhenEventIdAlreadyExists() {
        ProcessedKafkaEventStore store = new ProcessedKafkaEventStore(jdbcTemplate);
        when(jdbcTemplate.update(anyString(), any(), any(), any(), any(), any()))
            .thenThrow(new DuplicateKeyException("Duplicate entry 'evt-100' for key 'PRIMARY'"));

        boolean claimed = store.tryMarkProcessed(
            "evt-100", SmartStockTopics.SALES_CREATED, "SALE_CREATED", "smartstock-backend", "44"
        );

        assertFalse(claimed);
    }
}
