package com.smartstock.backend.common.audit;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AuditLogWriter {
    private final JdbcTemplate jdbcTemplate;
    private final JsonMapper jsonMapper;

    public AuditLogWriter(JdbcTemplate jdbcTemplate, JsonMapper jsonMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.jsonMapper = jsonMapper;
    }

    public void write(Long userId, String action, String entityType, Long entityId, Object details) {
        try {
            String json = jsonMapper.writeValueAsString(details);
            jdbcTemplate.update(
                "INSERT INTO audit_logs (user_id, action, entity_type, entity_id, details) "
                    + "VALUES (?, ?, ?, ?, CAST(? AS JSON))",
                userId, action, entityType, entityId, json
            );
        } catch (JacksonException exception) {
            throw new IllegalStateException("Audit details could not be serialized.", exception);
        }
    }
}
