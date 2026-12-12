package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.common.StockStatus;
import com.smartstock.backend.reporting.dto.common.StockStatusFilter;
import com.smartstock.backend.reporting.dto.report.InventoryStockCriteria;
import com.smartstock.backend.reporting.dto.report.InventoryStockRowResponse;
import com.smartstock.backend.reporting.dto.report.InventoryStockSummaryResponse;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.Map;

@Repository
public class InventoryReportQueryRepository {

    private static final Map<String, String> INVENTORY_SORT = Map.of(
        "productName", "p.name",
        "sku", "p.sku",
        "quantityOnHand", "quantity_on_hand",
        "stockValuation", "stock_valuation"
    );

    private static final Map<String, String> LOW_STOCK_SORT = Map.of(
        "shortfallQuantity", "shortfall_quantity",
        "quantityOnHand", "quantity_on_hand",
        "productName", "p.name",
        "sku", "p.sku"
    );

    private final NamedParameterJdbcTemplate jdbc;

    public InventoryReportQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<InventoryStockRowResponse> findInventoryStock(InventoryStockCriteria criteria, Pageable pageable) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, INVENTORY_SORT, "p.name ASC", "p.id ASC");
        String sql = """
            SELECT p.id AS product_id,
                   p.sku,
                   p.barcode,
                   p.name AS product_name,
                   c.name AS category_name,
                   p.unit,
                   p.is_active,
                   COALESCE(ib.quantity_on_hand, 0.0000) AS quantity_on_hand,
                   COALESCE(ib.quantity_reserved, 0.0000) AS quantity_reserved,
                   (COALESCE(ib.quantity_on_hand, 0.0000) - COALESCE(ib.quantity_reserved, 0.0000)) AS available_quantity,
                   p.reorder_level,
                   p.cost_price,
                   p.selling_price,
                   ROUND(COALESCE(ib.quantity_on_hand, 0.0000) * p.cost_price, 4) AS stock_valuation,
                   CASE
                       WHEN COALESCE(ib.quantity_on_hand, 0.0000) = 0 THEN 'OUT_OF_STOCK'
                       WHEN COALESCE(ib.quantity_on_hand, 0.0000) <= p.reorder_level THEN 'LOW_STOCK'
                       ELSE 'IN_STOCK'
                   END AS stock_status
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            LEFT JOIN categories c ON c.id = p.category_id
            """ + inventoryStockWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = inventoryStockParams(criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new InventoryStockRowResponse(
            rs.getLong("product_id"),
            rs.getString("sku"),
            rs.getString("barcode"),
            rs.getString("product_name"),
            rs.getString("category_name"),
            rs.getString("unit"),
            rs.getBoolean("is_active"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity_on_hand")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity_reserved")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("available_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("reorder_level")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("cost_price")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("selling_price")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("stock_valuation")),
            StockStatus.valueOf(rs.getString("stock_status"))
        ));
    }

    public long countInventoryStock(InventoryStockCriteria criteria) {
        String sql = """
            SELECT COUNT(p.id)
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            """ + inventoryStockWhere();
        Long count = jdbc.queryForObject(sql, inventoryStockParams(criteria), Long.class);
        return count == null ? 0L : count;
    }

    public InventoryStockSummaryResponse fetchInventoryStockSummary(InventoryStockCriteria criteria) {
        String sql = """
            SELECT COALESCE(SUM(ROUND(COALESCE(ib.quantity_on_hand, 0.0000) * p.cost_price, 4)), 0.0000) AS total_valuation,
                   COALESCE(SUM(ROUND(COALESCE(ib.quantity_on_hand, 0.0000) * p.selling_price, 4)), 0.0000) AS total_retail_value,
                   COUNT(p.id) AS total_skus
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            """ + inventoryStockWhere();
        return jdbc.queryForObject(sql, inventoryStockParams(criteria), (rs, rowNum) -> new InventoryStockSummaryResponse(
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_valuation")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_retail_value")),
            rs.getLong("total_skus")
        ));
    }

    public List<LowStockProductRowResponse> findLowStockProducts(LowStockCriteria criteria, Pageable pageable) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, LOW_STOCK_SORT, "shortfall_quantity DESC", "p.id ASC");
        String sql = """
            SELECT p.id AS product_id,
                   p.sku,
                   p.name AS product_name,
                   c.name AS category_name,
                   COALESCE(ib.quantity_on_hand, 0.0000) AS quantity_on_hand,
                   (COALESCE(ib.quantity_on_hand, 0.0000) - COALESCE(ib.quantity_reserved, 0.0000)) AS available_quantity,
                   p.reorder_level,
                   GREATEST(0.0000, p.reorder_level - COALESCE(ib.quantity_on_hand, 0.0000)) AS shortfall_quantity,
                   CASE
                       WHEN COALESCE(ib.quantity_on_hand, 0.0000) = 0 THEN 'OUT_OF_STOCK'
                       ELSE 'LOW_STOCK'
                   END AS stock_status,
                   p.cost_price,
                   ROUND(GREATEST(0.0000, p.reorder_level - COALESCE(ib.quantity_on_hand, 0.0000)) * p.cost_price, 4) AS estimated_reorder_cost
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            LEFT JOIN categories c ON c.id = p.category_id
            """ + lowStockWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = lowStockParams(criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new LowStockProductRowResponse(
            rs.getLong("product_id"),
            rs.getString("sku"),
            rs.getString("product_name"),
            rs.getString("category_name"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("quantity_on_hand")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("available_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("reorder_level")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("shortfall_quantity")),
            StockStatus.valueOf(rs.getString("stock_status")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("cost_price")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("estimated_reorder_cost"))
        ));
    }

    public long countLowStockProducts(LowStockCriteria criteria) {
        String sql = """
            SELECT COUNT(p.id)
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            """ + lowStockWhere();
        Long count = jdbc.queryForObject(sql, lowStockParams(criteria), Long.class);
        return count == null ? 0L : count;
    }

    private String inventoryStockWhere() {
        return """
            WHERE (:active IS NULL OR p.is_active = :active)
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
              AND (:search IS NULL OR p.sku LIKE :search OR p.name LIKE :search OR p.barcode LIKE :search)
              AND (
                  :stockStatus = 'ALL'
                  OR (:stockStatus = 'OUT_OF_STOCK' AND COALESCE(ib.quantity_on_hand, 0.0000) = 0)
                  OR (:stockStatus = 'LOW_STOCK' AND COALESCE(ib.quantity_on_hand, 0.0000) > 0 AND COALESCE(ib.quantity_on_hand, 0.0000) <= p.reorder_level)
                  OR (:stockStatus = 'IN_STOCK' AND COALESCE(ib.quantity_on_hand, 0.0000) > 0 AND COALESCE(ib.quantity_on_hand, 0.0000) > p.reorder_level)
              )
            """;
    }

    private MapSqlParameterSource inventoryStockParams(InventoryStockCriteria criteria) {
        Boolean active = criteria.active() == null ? Boolean.TRUE : criteria.active();
        StockStatusFilter status = criteria.stockStatus() == null ? StockStatusFilter.ALL : criteria.stockStatus();
        return new MapSqlParameterSource()
            .addValue("active", active, Types.BOOLEAN)
            .addValue("categoryId", criteria.categoryId(), Types.BIGINT)
            .addValue("search", ReportingSqlSupport.likePattern(criteria.search()), Types.VARCHAR)
            .addValue("stockStatus", status.name(), Types.VARCHAR);
    }

    private String lowStockWhere() {
        return """
            WHERE p.is_active = TRUE
              AND COALESCE(ib.quantity_on_hand, 0.0000) <= p.reorder_level
              AND (:outOfStockOnly = FALSE OR COALESCE(ib.quantity_on_hand, 0.0000) = 0)
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
              AND (:search IS NULL OR p.sku LIKE :search OR p.name LIKE :search)
            """;
    }

    private MapSqlParameterSource lowStockParams(LowStockCriteria criteria) {
        boolean outOfStockOnly = Boolean.TRUE.equals(criteria.outOfStockOnly());
        return new MapSqlParameterSource()
            .addValue("outOfStockOnly", outOfStockOnly, Types.BOOLEAN)
            .addValue("categoryId", criteria.categoryId(), Types.BIGINT)
            .addValue("search", ReportingSqlSupport.likePattern(criteria.search()), Types.VARCHAR);
    }
}
