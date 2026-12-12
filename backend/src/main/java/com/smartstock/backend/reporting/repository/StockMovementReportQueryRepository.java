package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportRowResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.Map;

@Repository
public class StockMovementReportQueryRepository {

    private static final Map<String, String> MOVEMENT_SORT = Map.of(
        "createdAt", "sm.created_at",
        "quantity", "sm.quantity",
        "movementType", "sm.movement_type"
    );

    private final NamedParameterJdbcTemplate jdbc;

    public StockMovementReportQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<StockMovementReportRowResponse> findStockMovements(
        DateRangeCriteria range, StockMovementReportCriteria criteria, Pageable pageable
    ) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, MOVEMENT_SORT, "sm.created_at DESC", "sm.id DESC");
        String sql = """
            SELECT sm.id AS movement_id,
                   sm.created_at,
                   sm.product_id,
                   p.sku,
                   p.name AS product_name,
                   CAST(sm.movement_type AS CHAR) AS movement_type,
                   sm.quantity,
                   sm.quantity_before,
                   sm.quantity_after,
                   sm.reference_type,
                   sm.reference_id,
                   sm.reason,
                   u.username AS performed_by_username
            FROM stock_movements sm
            JOIN products p ON p.id = sm.product_id
            JOIN users u ON u.id = sm.performed_by
            """ + movementWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = movementParams(range, criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new StockMovementReportRowResponse(
            rs.getLong("movement_id"),
            ReportingSqlSupport.toInstant(rs.getTimestamp("created_at")),
            rs.getLong("product_id"),
            rs.getString("sku"),
            rs.getString("product_name"),
            rs.getString("movement_type"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity_before")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity_after")),
            rs.getString("reference_type"),
            rs.getObject("reference_id") == null ? null : rs.getLong("reference_id"),
            rs.getString("reason"),
            rs.getString("performed_by_username")
        ));
    }

    public long countStockMovements(DateRangeCriteria range, StockMovementReportCriteria criteria) {
        String sql = "SELECT COUNT(sm.id) FROM stock_movements sm " + movementWhere();
        Long count = jdbc.queryForObject(sql, movementParams(range, criteria), Long.class);
        return count == null ? 0L : count;
    }

    private String movementWhere() {
        return """
            WHERE sm.created_at >= :startInstant
              AND sm.created_at < :endInstantExclusive
              AND (:productId IS NULL OR sm.product_id = :productId)
              AND (:movementType IS NULL OR sm.movement_type = :movementType)
              AND (:performedBy IS NULL OR sm.performed_by = :performedBy)
            """;
    }

    private MapSqlParameterSource movementParams(DateRangeCriteria range, StockMovementReportCriteria criteria) {
        return new MapSqlParameterSource()
            .addValue("startInstant", ReportingSqlSupport.toTimestamp(range.startInstant()))
            .addValue("endInstantExclusive", ReportingSqlSupport.toTimestamp(range.endInstantExclusive()))
            .addValue("productId", criteria.productId(), Types.BIGINT)
            .addValue("movementType", criteria.movementType() == null ? null : criteria.movementType().name(), Types.VARCHAR)
            .addValue("performedBy", criteria.performedBy(), Types.BIGINT);
    }
}
