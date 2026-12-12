package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.dashboard.RecentTransactionResponse;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DashboardQueryRepository {

    public record SalesAndReturnsSummary(
        BigDecimal totalGrossSales,
        BigDecimal totalReturnsCredited,
        long completedSalesCount
    ) {
    }

    public record GrossProfitTotals(
        BigDecimal grossRevenueExTax,
        BigDecimal returnedRevenueExTax,
        BigDecimal grossCogs,
        BigDecimal restockedCogs
    ) {
    }

    public record LiveInventorySnapshot(
        BigDecimal inventoryValuation,
        long lowStockCount,
        long outOfStockCount
    ) {
    }

    public record OutstandingPurchaseOrderSnapshot(
        long outstandingCount,
        BigDecimal outstandingValue
    ) {
    }

    public record TimeBucketSalesMetrics(
        Instant bucketInstant,
        long salesCount,
        BigDecimal grossSales,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal returnsCredited,
        BigDecimal amountCollected,
        BigDecimal refundsPaid
    ) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    public DashboardQueryRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public SalesAndReturnsSummary fetchSalesAndReturnsSummary(Instant start, Instant endExclusive) {
        MapSqlParameterSource params = timeParams(start, endExclusive);

        String salesSql = """
            SELECT COALESCE(SUM(s.total_amount), 0.0000) AS total_gross_sales,
                   COUNT(s.id) AS completed_sales_count
            FROM sales s
            WHERE s.status <> 'CANCELLED'
              AND s.sale_date >= :startInstant
              AND s.sale_date < :endInstantExclusive
            """;

        String returnsSql = """
            SELECT COALESCE(SUM(r.return_value_amount), 0.0000) AS total_returns_credited
            FROM sales_returns r
            WHERE r.status = 'COMPLETED'
              AND r.returned_at >= :startInstant
              AND r.returned_at < :endInstantExclusive
            """;

        SalesRow salesRow = jdbc.queryForObject(salesSql, params, (rs, rowNum) -> new SalesRow(
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_gross_sales")),
            rs.getLong("completed_sales_count")
        ));
        BigDecimal returnsCredited = ReportingSqlSupport.scale4(
            jdbc.queryForObject(returnsSql, params, BigDecimal.class)
        );
        return new SalesAndReturnsSummary(
            salesRow == null ? ReportingSqlSupport.ZERO : salesRow.totalGrossSales(),
            returnsCredited,
            salesRow == null ? 0L : salesRow.completedSalesCount()
        );
    }

    public GrossProfitTotals fetchGrossProfitTotals(Instant start, Instant endExclusive, Long categoryId) {
        MapSqlParameterSource params = timeParams(start, endExclusive)
            .addValue("categoryId", categoryId, Types.BIGINT);

        String salesSql = """
            SELECT COALESCE(SUM(si.line_subtotal - si.discount_amount), 0.0000) AS gross_revenue_ex_tax,
                   COALESCE(SUM(ROUND(si.quantity * si.cost_price, 4)), 0.0000) AS gross_cogs
            FROM sale_items si
            JOIN sales s ON s.id = si.sale_id
            JOIN products p ON p.id = si.product_id
            WHERE s.status <> 'CANCELLED'
              AND s.sale_date >= :startInstant
              AND s.sale_date < :endInstantExclusive
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
            """;

        String returnsSql = """
            SELECT COALESCE(SUM(ROUND((si.line_subtotal - si.discount_amount) * sri.quantity / si.quantity, 4)), 0.0000) AS returned_revenue_ex_tax,
                   COALESCE(SUM(CASE WHEN sri.disposition = 'RESTOCK' THEN ROUND(sri.quantity * si.cost_price, 4) ELSE 0.0000 END), 0.0000) AS restocked_cogs
            FROM sales_return_items sri
            JOIN sales_returns sr ON sr.id = sri.sales_return_id
            JOIN sale_items si ON si.id = sri.sale_item_id
            JOIN products p ON p.id = sri.product_id
            WHERE sr.status = 'COMPLETED'
              AND sr.returned_at >= :startInstant
              AND sr.returned_at < :endInstantExclusive
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
            """;

        BigDecimal[] salesTotals = jdbc.queryForObject(salesSql, params, (rs, rowNum) -> new BigDecimal[]{
            ReportingSqlSupport.scale4(rs.getBigDecimal("gross_revenue_ex_tax")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("gross_cogs"))
        });
        BigDecimal[] returnTotals = jdbc.queryForObject(returnsSql, params, (rs, rowNum) -> new BigDecimal[]{
            ReportingSqlSupport.scale4(rs.getBigDecimal("returned_revenue_ex_tax")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("restocked_cogs"))
        });

        return new GrossProfitTotals(
            salesTotals == null ? ReportingSqlSupport.ZERO : salesTotals[0],
            returnTotals == null ? ReportingSqlSupport.ZERO : returnTotals[0],
            salesTotals == null ? ReportingSqlSupport.ZERO : salesTotals[1],
            returnTotals == null ? ReportingSqlSupport.ZERO : returnTotals[1]
        );
    }

    public LiveInventorySnapshot fetchLiveInventorySnapshot() {
        String sql = """
            SELECT COALESCE(SUM(ROUND(COALESCE(ib.quantity_on_hand, 0.0000) * p.cost_price, 4)), 0.0000) AS inventory_valuation,
                   COALESCE(SUM(CASE WHEN COALESCE(ib.quantity_on_hand, 0.0000) <= p.reorder_level THEN 1 ELSE 0 END), 0) AS low_stock_count,
                   COALESCE(SUM(CASE WHEN COALESCE(ib.quantity_on_hand, 0.0000) = 0 THEN 1 ELSE 0 END), 0) AS out_of_stock_count
            FROM products p
            LEFT JOIN inventory_balances ib ON ib.product_id = p.id
            WHERE p.is_active = TRUE
            """;
        return jdbc.queryForObject(sql, new MapSqlParameterSource(), (rs, rowNum) -> new LiveInventorySnapshot(
            ReportingSqlSupport.scale4(rs.getBigDecimal("inventory_valuation")),
            rs.getLong("low_stock_count"),
            rs.getLong("out_of_stock_count")
        ));
    }

    public OutstandingPurchaseOrderSnapshot fetchOutstandingPurchaseOrderSnapshot() {
        String sql = """
            SELECT COUNT(po.id) AS outstanding_count,
                   COALESCE(SUM(po.total_amount), 0.0000) AS outstanding_value
            FROM purchase_orders po
            WHERE po.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED')
            """;
        return jdbc.queryForObject(sql, new MapSqlParameterSource(), (rs, rowNum) -> new OutstandingPurchaseOrderSnapshot(
            rs.getLong("outstanding_count"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("outstanding_value"))
        ));
    }

    public List<RecentTransactionResponse> fetchRecentTransactions(int limit) {
        String sql = """
            SELECT transaction_type, reference_id, reference_number, amount, status, actor_username, occurred_at
            FROM (
                (SELECT 'SALE' AS transaction_type,
                        s.id AS reference_id,
                        s.invoice_number AS reference_number,
                        s.total_amount AS amount,
                        CAST(s.status AS CHAR) AS status,
                        u.username AS actor_username,
                        s.sale_date AS occurred_at
                 FROM sales s
                 JOIN users u ON u.id = s.cashier_id
                 WHERE s.status <> 'CANCELLED'
                 ORDER BY s.sale_date DESC, s.id DESC
                 LIMIT :limit)
                UNION ALL
                (SELECT 'SALES_RETURN' AS transaction_type,
                        sr.id AS reference_id,
                        sr.return_number AS reference_number,
                        sr.return_value_amount AS amount,
                        CAST(sr.status AS CHAR) AS status,
                        u.username AS actor_username,
                        sr.returned_at AS occurred_at
                 FROM sales_returns sr
                 JOIN users u ON u.id = sr.processed_by
                 WHERE sr.status = 'COMPLETED'
                 ORDER BY sr.returned_at DESC, sr.id DESC
                 LIMIT :limit)
                UNION ALL
                (SELECT 'GOODS_RECEIPT' AS transaction_type,
                        gr.id AS reference_id,
                        gr.receipt_number AS reference_number,
                        COALESCE(gri_totals.receipt_total, 0.0000) AS amount,
                        gr.status_after_receipt AS status,
                        gr.received_by_username AS actor_username,
                        gr.received_at AS occurred_at
                 FROM goods_receipts gr
                 LEFT JOIN (
                     SELECT goods_receipt_id, SUM(ROUND(quantity * unit_cost, 4)) AS receipt_total
                     FROM goods_receipt_items
                     GROUP BY goods_receipt_id
                 ) gri_totals ON gri_totals.goods_receipt_id = gr.id
                 ORDER BY gr.received_at DESC, gr.id DESC
                 LIMIT :limit)
            ) recent
            ORDER BY occurred_at DESC, reference_id DESC
            LIMIT :limit
            """;

        return jdbc.query(
            sql,
            new MapSqlParameterSource("limit", limit),
            (rs, rowNum) -> new RecentTransactionResponse(
                rs.getString("transaction_type"),
                rs.getLong("reference_id"),
                rs.getString("reference_number"),
                ReportingSqlSupport.scale4(rs.getBigDecimal("amount")),
                rs.getString("status"),
                rs.getString("actor_username"),
                ReportingSqlSupport.toInstant(rs.getTimestamp("occurred_at"))
            )
        );
    }

    public List<TimeBucketSalesMetrics> fetchHourlySalesAndReturns(Instant start, Instant endExclusive) {
        MapSqlParameterSource params = timeParams(start, endExclusive);
        Map<Long, BucketAccumulator> buckets = new HashMap<>();

        // 15-minute UTC epoch buckets remain exact across all IANA offsets (including :30 and :45)
        String salesSql = """
            SELECT FLOOR(UNIX_TIMESTAMP(s.sale_date) / 900) * 900 AS bucket_epoch,
                   COUNT(s.id) AS sales_count,
                   COALESCE(SUM(s.total_amount), 0.0000) AS gross_sales,
                   COALESCE(SUM(s.discount_amount), 0.0000) AS discount_total,
                   COALESCE(SUM(s.tax_amount), 0.0000) AS tax_total,
                   COALESCE(SUM(s.amount_paid), 0.0000) AS amount_collected
            FROM sales s
            WHERE s.status <> 'CANCELLED'
              AND s.sale_date >= :startInstant
              AND s.sale_date < :endInstantExclusive
            GROUP BY bucket_epoch
            """;

        String returnsSql = """
            SELECT FLOOR(UNIX_TIMESTAMP(sr.returned_at) / 900) * 900 AS bucket_epoch,
                   COALESCE(SUM(sr.return_value_amount), 0.0000) AS returns_credited
            FROM sales_returns sr
            WHERE sr.status = 'COMPLETED'
              AND sr.returned_at >= :startInstant
              AND sr.returned_at < :endInstantExclusive
            GROUP BY bucket_epoch
            """;

        String refundsSql = """
            SELECT FLOOR(UNIX_TIMESTAMP(f.refunded_at) / 900) * 900 AS bucket_epoch,
                   COALESCE(SUM(f.amount), 0.0000) AS refunds_paid
            FROM sales_return_refunds f
            JOIN sales_returns sr ON sr.id = f.sales_return_id
            WHERE sr.status = 'COMPLETED'
              AND f.refunded_at >= :startInstant
              AND f.refunded_at < :endInstantExclusive
            GROUP BY bucket_epoch
            """;

        jdbc.query(salesSql, params, rs -> {
            long epoch = rs.getLong("bucket_epoch");
            BucketAccumulator acc = buckets.computeIfAbsent(epoch, k -> new BucketAccumulator());
            acc.salesCount += rs.getLong("sales_count");
            acc.grossSales = acc.grossSales.add(ReportingSqlSupport.scale4(rs.getBigDecimal("gross_sales")));
            acc.discountTotal = acc.discountTotal.add(ReportingSqlSupport.scale4(rs.getBigDecimal("discount_total")));
            acc.taxTotal = acc.taxTotal.add(ReportingSqlSupport.scale4(rs.getBigDecimal("tax_total")));
            acc.amountCollected = acc.amountCollected.add(ReportingSqlSupport.scale4(rs.getBigDecimal("amount_collected")));
        });

        jdbc.query(returnsSql, params, rs -> {
            long epoch = rs.getLong("bucket_epoch");
            BucketAccumulator acc = buckets.computeIfAbsent(epoch, k -> new BucketAccumulator());
            acc.returnsCredited = acc.returnsCredited.add(ReportingSqlSupport.scale4(rs.getBigDecimal("returns_credited")));
        });

        jdbc.query(refundsSql, params, rs -> {
            long epoch = rs.getLong("bucket_epoch");
            BucketAccumulator acc = buckets.computeIfAbsent(epoch, k -> new BucketAccumulator());
            acc.refundsPaid = acc.refundsPaid.add(ReportingSqlSupport.scale4(rs.getBigDecimal("refunds_paid")));
        });

        List<TimeBucketSalesMetrics> result = new ArrayList<>(buckets.size());
        buckets.entrySet().stream()
            .sorted(Comparator.comparingLong(Map.Entry::getKey))
            .forEach(entry -> {
                BucketAccumulator acc = entry.getValue();
                result.add(new TimeBucketSalesMetrics(
                    Instant.ofEpochSecond(entry.getKey()),
                    acc.salesCount,
                    ReportingSqlSupport.scale4(acc.grossSales),
                    ReportingSqlSupport.scale4(acc.discountTotal),
                    ReportingSqlSupport.scale4(acc.taxTotal),
                    ReportingSqlSupport.scale4(acc.returnsCredited),
                    ReportingSqlSupport.scale4(acc.amountCollected),
                    ReportingSqlSupport.scale4(acc.refundsPaid)
                ));
            });
        return result;
    }

    private MapSqlParameterSource timeParams(Instant start, Instant endExclusive) {
        return new MapSqlParameterSource()
            .addValue("startInstant", ReportingSqlSupport.toTimestamp(start))
            .addValue("endInstantExclusive", ReportingSqlSupport.toTimestamp(endExclusive));
    }

    private record SalesRow(BigDecimal totalGrossSales, long completedSalesCount) {
    }

    private static final class BucketAccumulator {
        long salesCount = 0L;
        BigDecimal grossSales = ReportingSqlSupport.ZERO;
        BigDecimal discountTotal = ReportingSqlSupport.ZERO;
        BigDecimal taxTotal = ReportingSqlSupport.ZERO;
        BigDecimal returnsCredited = ReportingSqlSupport.ZERO;
        BigDecimal amountCollected = ReportingSqlSupport.ZERO;
        BigDecimal refundsPaid = ReportingSqlSupport.ZERO;
    }
}
