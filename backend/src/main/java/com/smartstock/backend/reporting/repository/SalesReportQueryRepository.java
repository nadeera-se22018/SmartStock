package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportCriteria;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportRowResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import org.springframework.data.domain.Pageable;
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
public class SalesReportQueryRepository {

    public record TimeBucketGrossProfitMetrics(
        Instant bucketInstant,
        BigDecimal grossRevenueExTax,
        BigDecimal returnedRevenueExTax,
        BigDecimal grossCogs,
        BigDecimal restockedCogs
    ) {
    }

    private static final Map<String, String> PRODUCT_SALES_SORT = Map.of(
        "netSales", "net_sales",
        "unitsSold", "units_sold",
        "grossProfitEstimate", "gross_profit_estimate",
        "productName", "product_name",
        "sku", "sku"
    );

    private static final Map<String, String> SALES_RETURN_SORT = Map.of(
        "returnedAt", "sr.returned_at",
        "returnValueAmount", "sr.return_value_amount",
        "returnNumber", "sr.return_number"
    );

    private final NamedParameterJdbcTemplate jdbc;
    private final DashboardQueryRepository dashboardQueryRepository;

    public SalesReportQueryRepository(
        NamedParameterJdbcTemplate jdbc,
        DashboardQueryRepository dashboardQueryRepository
    ) {
        this.jdbc = jdbc;
        this.dashboardQueryRepository = dashboardQueryRepository;
    }

    public List<TimeBucketSalesMetrics> fetchHourlySalesSummary(Instant start, Instant endExclusive) {
        return dashboardQueryRepository.fetchHourlySalesAndReturns(start, endExclusive);
    }

    public List<TimeBucketGrossProfitMetrics> fetchHourlyGrossProfit(
        Instant start, Instant endExclusive, Long categoryId
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("startInstant", ReportingSqlSupport.toTimestamp(start))
            .addValue("endInstantExclusive", ReportingSqlSupport.toTimestamp(endExclusive))
            .addValue("categoryId", categoryId, Types.BIGINT);

        Map<Long, ProfitAccumulator> buckets = new HashMap<>();

        String salesSql = """
            SELECT FLOOR(UNIX_TIMESTAMP(s.sale_date) / 900) * 900 AS bucket_epoch,
                   COALESCE(SUM(si.line_subtotal - si.discount_amount), 0.0000) AS gross_revenue_ex_tax,
                   COALESCE(SUM(ROUND(si.quantity * si.cost_price, 4)), 0.0000) AS gross_cogs
            FROM sale_items si
            JOIN sales s ON s.id = si.sale_id
            JOIN products p ON p.id = si.product_id
            WHERE s.status <> 'CANCELLED'
              AND s.sale_date >= :startInstant
              AND s.sale_date < :endInstantExclusive
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
            GROUP BY bucket_epoch
            """;

        String returnsSql = """
            SELECT FLOOR(UNIX_TIMESTAMP(sr.returned_at) / 900) * 900 AS bucket_epoch,
                   COALESCE(SUM(ROUND((si.line_subtotal - si.discount_amount) * sri.quantity / si.quantity, 4)), 0.0000) AS returned_revenue_ex_tax,
                   COALESCE(SUM(CASE WHEN sri.disposition = 'RESTOCK' THEN ROUND(sri.quantity * si.cost_price, 4) ELSE 0.0000 END), 0.0000) AS restocked_cogs
            FROM sales_return_items sri
            JOIN sales_returns sr ON sr.id = sri.sales_return_id
            JOIN sale_items si ON si.id = sri.sale_item_id
            JOIN products p ON p.id = sri.product_id
            WHERE sr.status = 'COMPLETED'
              AND sr.returned_at >= :startInstant
              AND sr.returned_at < :endInstantExclusive
              AND (:categoryId IS NULL OR p.category_id = :categoryId)
            GROUP BY bucket_epoch
            """;

        jdbc.query(salesSql, params, rs -> {
            long epoch = rs.getLong("bucket_epoch");
            ProfitAccumulator acc = buckets.computeIfAbsent(epoch, k -> new ProfitAccumulator());
            acc.grossRevenueExTax = acc.grossRevenueExTax.add(ReportingSqlSupport.scale4(rs.getBigDecimal("gross_revenue_ex_tax")));
            acc.grossCogs = acc.grossCogs.add(ReportingSqlSupport.scale4(rs.getBigDecimal("gross_cogs")));
        });

        jdbc.query(returnsSql, params, rs -> {
            long epoch = rs.getLong("bucket_epoch");
            ProfitAccumulator acc = buckets.computeIfAbsent(epoch, k -> new ProfitAccumulator());
            acc.returnedRevenueExTax = acc.returnedRevenueExTax.add(ReportingSqlSupport.scale4(rs.getBigDecimal("returned_revenue_ex_tax")));
            acc.restockedCogs = acc.restockedCogs.add(ReportingSqlSupport.scale4(rs.getBigDecimal("restocked_cogs")));
        });

        List<TimeBucketGrossProfitMetrics> result = new ArrayList<>(buckets.size());
        buckets.entrySet().stream()
            .sorted(Comparator.comparingLong(Map.Entry::getKey))
            .forEach(entry -> {
                ProfitAccumulator acc = entry.getValue();
                result.add(new TimeBucketGrossProfitMetrics(
                    Instant.ofEpochSecond(entry.getKey()),
                    ReportingSqlSupport.scale4(acc.grossRevenueExTax),
                    ReportingSqlSupport.scale4(acc.returnedRevenueExTax),
                    ReportingSqlSupport.scale4(acc.grossCogs),
                    ReportingSqlSupport.scale4(acc.restockedCogs)
                ));
            });
        return result;
    }

    public List<ProductSalesRowResponse> findProductSales(
        DateRangeCriteria range, ProductSalesCriteria criteria, Pageable pageable
    ) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, PRODUCT_SALES_SORT, "net_sales DESC", "product_id ASC");
        String sql = productSalesCte() + """
            SELECT product_id, sku, product_name, category_name,
                   units_sold, units_returned, net_units_sold,
                   gross_revenue_ex_tax, tax_amount, gross_sales,
                   returns_credited, net_sales, estimated_cogs, gross_profit_estimate
            FROM product_sales_rows
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = productSalesParams(range, criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new ProductSalesRowResponse(
            rs.getLong("product_id"),
            rs.getString("sku"),
            rs.getString("product_name"),
            rs.getString("category_name"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("units_sold")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("units_returned")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("net_units_sold")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("gross_revenue_ex_tax")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("tax_amount")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("gross_sales")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("returns_credited")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("net_sales")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("estimated_cogs")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("gross_profit_estimate"))
        ));
    }

    public long countProductSales(DateRangeCriteria range, ProductSalesCriteria criteria) {
        String sql = productSalesCte() + "SELECT COUNT(*) FROM product_sales_rows";
        Long count = jdbc.queryForObject(sql, productSalesParams(range, criteria), Long.class);
        return count == null ? 0L : count;
    }

    public List<SalesReturnReportRowResponse> findSalesReturns(
        DateRangeCriteria range, SalesReturnReportCriteria criteria, Pageable pageable
    ) {
        String orderBy = ReportingSqlSupport.buildOrderBy(pageable, SALES_RETURN_SORT, "sr.returned_at DESC", "sr.id DESC");
        String sql = """
            SELECT sr.id AS return_id,
                   sr.return_number,
                   sr.sale_id,
                   s.invoice_number,
                   sr.returned_at,
                   sr.reason,
                   u.username AS processed_by_username,
                   COALESCE(item_agg.total_returned_quantity, 0.0000) AS total_returned_quantity,
                   COALESCE(item_agg.restocked_quantity, 0.0000) AS restocked_quantity,
                   COALESCE(item_agg.non_restocked_quantity, 0.0000) AS non_restocked_quantity,
                   sr.return_value_amount,
                   COALESCE(refund_agg.refunded_amount, 0.0000) AS refunded_amount,
                   (sr.return_value_amount - COALESCE(refund_agg.refunded_amount, 0.0000)) AS unrefunded_credit
            FROM sales_returns sr
            JOIN sales s ON s.id = sr.sale_id
            JOIN users u ON u.id = sr.processed_by
            LEFT JOIN (
                SELECT sri.sales_return_id,
                       SUM(sri.quantity) AS total_returned_quantity,
                       SUM(CASE WHEN sri.disposition = 'RESTOCK' THEN sri.quantity ELSE 0.0000 END) AS restocked_quantity,
                       SUM(CASE WHEN sri.disposition = 'DO_NOT_RESTOCK' THEN sri.quantity ELSE 0.0000 END) AS non_restocked_quantity
                FROM sales_return_items sri
                GROUP BY sri.sales_return_id
            ) item_agg ON item_agg.sales_return_id = sr.id
            LEFT JOIN (
                SELECT f.sales_return_id,
                       SUM(f.amount) AS refunded_amount
                FROM sales_return_refunds f
                GROUP BY f.sales_return_id
            ) refund_agg ON refund_agg.sales_return_id = sr.id
            """ + salesReturnsWhere() + """
            ORDER BY\s""" + orderBy + """
             LIMIT :limit OFFSET :offset
            """;

        MapSqlParameterSource params = salesReturnParams(range, criteria)
            .addValue("limit", pageable.getPageSize())
            .addValue("offset", pageable.getOffset());

        return jdbc.query(sql, params, (rs, rowNum) -> new SalesReturnReportRowResponse(
            rs.getLong("return_id"),
            rs.getString("return_number"),
            rs.getLong("sale_id"),
            rs.getString("invoice_number"),
            ReportingSqlSupport.toInstant(rs.getTimestamp("returned_at")),
            rs.getString("reason"),
            rs.getString("processed_by_username"),
            ReportingSqlSupport.scale4(rs.getBigDecimal("total_returned_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("restocked_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("non_restocked_quantity")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("return_value_amount")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("refunded_amount")),
            ReportingSqlSupport.scale4(rs.getBigDecimal("unrefunded_credit"))
        ));
    }

    public long countSalesReturns(DateRangeCriteria range, SalesReturnReportCriteria criteria) {
        String sql = """
            SELECT COUNT(sr.id)
            FROM sales_returns sr
            JOIN sales s ON s.id = sr.sale_id
            """ + salesReturnsWhere();
        Long count = jdbc.queryForObject(sql, salesReturnParams(range, criteria), Long.class);
        return count == null ? 0L : count;
    }

    private String productSalesCte() {
        return """
            WITH sold_agg AS (
                SELECT si.product_id,
                       SUM(si.quantity) AS units_sold,
                       SUM(si.line_subtotal - si.discount_amount) AS gross_revenue_ex_tax,
                       SUM(si.tax_amount) AS tax_amount,
                       SUM(si.line_total) AS gross_sales,
                       SUM(ROUND(si.quantity * si.cost_price, 4)) AS gross_cogs
                FROM sale_items si
                JOIN sales s ON s.id = si.sale_id
                WHERE s.status <> 'CANCELLED'
                  AND s.sale_date >= :startInstant
                  AND s.sale_date < :endInstantExclusive
                GROUP BY si.product_id
            ),
            return_agg AS (
                SELECT sri.product_id,
                       SUM(sri.quantity) AS units_returned,
                       SUM(sri.return_value_amount) AS returns_credited,
                       SUM(ROUND((si.line_subtotal - si.discount_amount) * sri.quantity / si.quantity, 4)) AS returned_revenue_ex_tax,
                       SUM(CASE WHEN sri.disposition = 'RESTOCK' THEN ROUND(sri.quantity * si.cost_price, 4) ELSE 0.0000 END) AS restocked_cogs
                FROM sales_return_items sri
                JOIN sales_returns sr ON sr.id = sri.sales_return_id
                JOIN sale_items si ON si.id = sri.sale_item_id
                WHERE sr.status = 'COMPLETED'
                  AND sr.returned_at >= :startInstant
                  AND sr.returned_at < :endInstantExclusive
                GROUP BY sri.product_id
            ),
            product_sales_rows AS (
                SELECT p.id AS product_id,
                       p.sku,
                       p.name AS product_name,
                       c.name AS category_name,
                       COALESCE(sa.units_sold, 0.0000) AS units_sold,
                       COALESCE(ra.units_returned, 0.0000) AS units_returned,
                       (COALESCE(sa.units_sold, 0.0000) - COALESCE(ra.units_returned, 0.0000)) AS net_units_sold,
                       COALESCE(sa.gross_revenue_ex_tax, 0.0000) AS gross_revenue_ex_tax,
                       COALESCE(sa.tax_amount, 0.0000) AS tax_amount,
                       COALESCE(sa.gross_sales, 0.0000) AS gross_sales,
                       COALESCE(ra.returns_credited, 0.0000) AS returns_credited,
                       (COALESCE(sa.gross_sales, 0.0000) - COALESCE(ra.returns_credited, 0.0000)) AS net_sales,
                       (COALESCE(sa.gross_cogs, 0.0000) - COALESCE(ra.restocked_cogs, 0.0000)) AS estimated_cogs,
                       ((COALESCE(sa.gross_revenue_ex_tax, 0.0000) - COALESCE(ra.returned_revenue_ex_tax, 0.0000))
                           - (COALESCE(sa.gross_cogs, 0.0000) - COALESCE(ra.restocked_cogs, 0.0000))) AS gross_profit_estimate
                FROM products p
                LEFT JOIN categories c ON c.id = p.category_id
                LEFT JOIN sold_agg sa ON sa.product_id = p.id
                LEFT JOIN return_agg ra ON ra.product_id = p.id
                WHERE (sa.product_id IS NOT NULL OR ra.product_id IS NOT NULL)
                  AND (:categoryId IS NULL OR p.category_id = :categoryId)
                  AND (:productId IS NULL OR p.id = :productId)
                  AND (:search IS NULL OR p.sku LIKE :search OR p.name LIKE :search)
            )
            """;
    }

    private MapSqlParameterSource productSalesParams(DateRangeCriteria range, ProductSalesCriteria criteria) {
        return new MapSqlParameterSource()
            .addValue("startInstant", ReportingSqlSupport.toTimestamp(range.startInstant()))
            .addValue("endInstantExclusive", ReportingSqlSupport.toTimestamp(range.endInstantExclusive()))
            .addValue("categoryId", criteria.categoryId(), Types.BIGINT)
            .addValue("productId", criteria.productId(), Types.BIGINT)
            .addValue("search", ReportingSqlSupport.likePattern(criteria.search()), Types.VARCHAR);
    }

    private String salesReturnsWhere() {
        return """
            WHERE sr.status = 'COMPLETED'
              AND sr.returned_at >= :startInstant
              AND sr.returned_at < :endInstantExclusive
              AND (:cashierId IS NULL OR sr.processed_by = :cashierId)
              AND (:disposition IS NULL OR EXISTS (
                  SELECT 1 FROM sales_return_items sri_f
                  WHERE sri_f.sales_return_id = sr.id
                    AND sri_f.disposition = :disposition
              ))
              AND (:search IS NULL OR sr.return_number LIKE :search OR s.invoice_number LIKE :search)
            """;
    }

    private MapSqlParameterSource salesReturnParams(DateRangeCriteria range, SalesReturnReportCriteria criteria) {
        return new MapSqlParameterSource()
            .addValue("startInstant", ReportingSqlSupport.toTimestamp(range.startInstant()))
            .addValue("endInstantExclusive", ReportingSqlSupport.toTimestamp(range.endInstantExclusive()))
            .addValue("cashierId", criteria.cashierId(), Types.BIGINT)
            .addValue("disposition", criteria.disposition() == null ? null : criteria.disposition().name(), Types.VARCHAR)
            .addValue("search", ReportingSqlSupport.likePattern(criteria.search()), Types.VARCHAR);
    }

    private static final class ProfitAccumulator {
        BigDecimal grossRevenueExTax = ReportingSqlSupport.ZERO;
        BigDecimal returnedRevenueExTax = ReportingSqlSupport.ZERO;
        BigDecimal grossCogs = ReportingSqlSupport.ZERO;
        BigDecimal restockedCogs = ReportingSqlSupport.ZERO;
    }
}
