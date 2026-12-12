package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.report.PurchaseHistoryCriteria;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryRowResponse;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionCriteria;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionRowResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Repository
public class PurchasingReportQueryRepository {

    private static final Map<String, String> PURCHASE_HISTORY_SORT = Map.of(
        "orderDate", "po.order_date",
        "orderNumber", "po.order_number",
        "totalAmount", "po.total_amount",
        "status", "po.status"
    );

    private static final Map<String, String> SUPPLIER_TRANSACTION_SORT = Map.of(
        "totalOrderedAmount", "total_ordered_amount",
        "outstandingAmount", "outstanding_amount",
        "totalOrderCount", "total_order_count",
        "supplierName", "sup.name"
    );

    private final NamedParameterJdbcTemplate jdbc;

    public PurchasingReportQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PurchaseHistoryRowResponse> findPurchaseHistory(
        LocalDate fromDate, LocalDate toDate, PurchaseHistoryCriteria criteria, Pageable pageable
    ) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, PURCHASE_HISTORY_SORT, "po.order_date DESC", "po.id DESC");
        String sql = """
            SELECT po.id AS purchase_order_id,
                   po.order_number,
                   po.supplier_id,
                   sup.name AS supplier_name,
                   CAST(po.status AS CHAR) AS status,
                   po.order_date,
                   po.expected_date,
                   COALESCE(item_agg.item_count, 0) AS item_count,
                   COALESCE(item_agg.total_ordered_quantity, 0.0000) AS total_ordered_quantity,
                   COALESCE(item_agg.total_received_quantity, 0.0000) AS total_received_quantity,
                   po.subtotal,
                   po.tax_amount,
                   po.total_amount,
                   u.username AS created_by_username
            FROM purchase_orders po
            JOIN suppliers sup ON sup.id = po.supplier_id
            JOIN users u ON u.id = po.created_by
            LEFT JOIN (
                SELECT poi.purchase_order_id,
                       COUNT(poi.id) AS item_count,
                       SUM(poi.ordered_quantity) AS total_ordered_quantity,
                       SUM(poi.received_quantity) AS total_received_quantity
                FROM purchase_order_items poi
                GROUP BY poi.purchase_order_id
            ) item_agg ON item_agg.purchase_order_id = po.id
            """ + purchaseHistoryWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = purchaseHistoryParams(fromDate, toDate, criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new PurchaseHistoryRowResponse(
            rs.getLong("purchase_order_id"),
            rs.getString("order_number"),
            rs.getLong("supplier_id"),
            rs.getString("supplier_name"),
            rs.getString("status"),
            ReportingSqlSupport.toLocalDate(rs.getDate("order_date")),
            ReportingSqlSupport.toLocalDate(rs.getDate("expected_date")),
            rs.getLong("item_count"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_ordered_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_received_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("subtotal")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("tax_amount")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_amount")),
            rs.getString("created_by_username")
        ));
    }

    public long countPurchaseHistory(LocalDate fromDate, LocalDate toDate, PurchaseHistoryCriteria criteria) {
        String sql = "SELECT COUNT(po.id) FROM purchase_orders po " + purchaseHistoryWhere();
        Long count = jdbc.queryForObject(sql, purchaseHistoryParams(fromDate, toDate, criteria), Long.class);
        return count == null ? 0L : count;
    }

    public List<SupplierTransactionRowResponse> findSupplierTransactions(
        LocalDate fromDate, LocalDate toDate, SupplierTransactionCriteria criteria, Pageable pageable
    ) {
        String orderBy = ReportingSqlSupport.buildOrderBy(
            pageable, SUPPLIER_TRANSACTION_SORT, "total_ordered_amount DESC", "sup.id ASC"
        );
        String sql = """
            SELECT sup.id AS supplier_id,
                   sup.name AS supplier_name,
                   sup.is_active,
                   COALESCE(po_agg.total_order_count, 0) AS total_order_count,
                   COALESCE(po_agg.outstanding_order_count, 0) AS outstanding_order_count,
                   COALESCE(po_agg.received_order_count, 0) AS received_order_count,
                   COALESCE(po_agg.cancelled_order_count, 0) AS cancelled_order_count,
                   COALESCE(po_agg.total_ordered_amount, 0.0000) AS total_ordered_amount,
                   COALESCE(po_agg.outstanding_amount, 0.0000) AS outstanding_amount,
                   COALESCE(gr_agg.goods_receipt_count, 0) AS goods_receipt_count,
                   po_agg.last_order_date
            FROM suppliers sup
            LEFT JOIN (
                SELECT po.supplier_id,
                       COUNT(po.id) AS total_order_count,
                       SUM(CASE WHEN po.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED') THEN 1 ELSE 0 END) AS outstanding_order_count,
                       SUM(CASE WHEN po.status = 'RECEIVED' THEN 1 ELSE 0 END) AS received_order_count,
                       SUM(CASE WHEN po.status = 'CANCELLED' THEN 1 ELSE 0 END) AS cancelled_order_count,
                       COALESCE(SUM(CASE WHEN po.status <> 'CANCELLED' THEN po.total_amount ELSE 0.0000 END), 0.0000) AS total_ordered_amount,
                       COALESCE(SUM(CASE WHEN po.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED') THEN po.total_amount ELSE 0.0000 END), 0.0000) AS outstanding_amount,
                       MAX(po.order_date) AS last_order_date
                FROM purchase_orders po
                WHERE po.order_date >= :fromDate
                  AND po.order_date <= :toDate
                GROUP BY po.supplier_id
            ) po_agg ON po_agg.supplier_id = sup.id
            LEFT JOIN (
                SELECT po.supplier_id,
                       COUNT(gr.id) AS goods_receipt_count
                FROM goods_receipts gr
                JOIN purchase_orders po ON po.id = gr.purchase_order_id
                WHERE po.order_date >= :fromDate
                  AND po.order_date <= :toDate
                GROUP BY po.supplier_id
            ) gr_agg ON gr_agg.supplier_id = sup.id
            """ + supplierTransactionWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = supplierTransactionParams(fromDate, toDate, criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new SupplierTransactionRowResponse(
            rs.getLong("supplier_id"),
            rs.getString("supplier_name"),
            rs.getBoolean("is_active"),
            rs.getLong("total_order_count"),
            rs.getLong("outstanding_order_count"),
            rs.getLong("received_order_count"),
            rs.getLong("cancelled_order_count"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_ordered_amount")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("outstanding_amount")),
            rs.getLong("goods_receipt_count"),
            ReportingSqlSupport.toLocalDate(rs.getDate("last_order_date"))
        ));
    }

    public long countSupplierTransactions(LocalDate fromDate, LocalDate toDate, SupplierTransactionCriteria criteria) {
        String sql = "SELECT COUNT(sup.id) FROM suppliers sup " + supplierTransactionWhere();
        Long count = jdbc.queryForObject(sql, supplierTransactionParams(fromDate, toDate, criteria), Long.class);
        return count == null ? 0L : count;
    }

    private String purchaseHistoryWhere() {
        return """
            WHERE po.order_date >= :fromDate
              AND po.order_date <= :toDate
              AND (:supplierId IS NULL OR po.supplier_id = :supplierId)
              AND ((:status IS NULL AND po.status <> 'CANCELLED') OR po.status = :status)
            """;
    }

    private MapSqlParameterSource purchaseHistoryParams(
        LocalDate fromDate, LocalDate toDate, PurchaseHistoryCriteria criteria
    ) {
        return new MapSqlParameterSource()
            .addValue("fromDate", fromDate, Types.DATE)
            .addValue("toDate", toDate, Types.DATE)
            .addValue("supplierId", criteria.supplierId(), Types.BIGINT)
            .addValue("status", criteria.status() == null ? null : criteria.status().name(), Types.VARCHAR);
    }

    private String supplierTransactionWhere() {
        return """
            WHERE (:supplierId IS NULL OR sup.id = :supplierId)
              AND (:active IS NULL OR sup.is_active = :active)
            """;
    }

    private MapSqlParameterSource supplierTransactionParams(
        LocalDate fromDate, LocalDate toDate, SupplierTransactionCriteria criteria
    ) {
        return new MapSqlParameterSource()
            .addValue("fromDate", fromDate, Types.DATE)
            .addValue("toDate", toDate, Types.DATE)
            .addValue("supplierId", criteria.supplierId(), Types.BIGINT)
            .addValue("active", criteria.active(), Types.BOOLEAN);
    }
}
