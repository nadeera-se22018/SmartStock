package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.RecentTransactionResponse;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.GrossProfitTotals;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.LiveInventorySnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.OutstandingPurchaseOrderSnapshot;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.SalesAndReturnsSummary;
import com.smartstock.backend.reporting.repository.DashboardQueryRepository.TimeBucketSalesMetrics;
import com.smartstock.backend.reporting.service.ReportingPeriodGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
    "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "jwt.expiration-ms=3600000",
    "spring.kafka.listener.auto-startup=false"
})
@Transactional
class DashboardQueryRepositoryTest {

    @Autowired private DashboardQueryRepository repository;
    @Autowired private NamedParameterJdbcTemplate jdbc;
    @Autowired private ReportingPeriodGenerator periodGenerator;

    @Test
    void calculatesExactSalesReturnsGrossProfitAndExcludesCancelledWithoutJoinFanOut() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long userId = insertUser("rpt_u_" + tag);
        Long categoryId = insertCategory("RptCat_" + tag);
        Long productId = insertProduct(categoryId, "RPT-SKU-" + tag, "Widget " + tag,
            new BigDecimal("10.0000"), new BigDecimal("25.0000"), new BigDecimal("5.0000"));

        // Window: 2035-04-01 .. 2035-04-10 UTC (isolated future window)
        Instant start = Instant.parse("2035-04-01T00:00:00Z");
        Instant endExclusive = Instant.parse("2035-04-11T00:00:00Z");

        // Sale 1 (COMPLETED): qty 4, unit 25, cost 10, subtotal 100, discount 10, tax 9, total 99, paid 99
        Long sale1 = insertSale(userId, "INV-RPT-1-" + tag, "PARTIALLY_RETURNED", "PAID",
            Instant.parse("2035-04-02T10:00:00Z"),
            new BigDecimal("100.0000"), new BigDecimal("10.0000"), new BigDecimal("9.0000"),
            new BigDecimal("99.0000"), new BigDecimal("99.0000"));
        Long saleItem1 = insertSaleItem(sale1, productId, "RPT-SKU-" + tag, "Widget",
            new BigDecimal("4.0000"), new BigDecimal("25.0000"), new BigDecimal("10.0000"),
            new BigDecimal("100.0000"), new BigDecimal("10.0000"), new BigDecimal("9.0000"), new BigDecimal("99.0000"));

        // Sale 2 (CANCELLED): must be excluded from all metrics
        Long cancelledSale = insertSale(userId, "INV-RPT-C-" + tag, "CANCELLED", "UNPAID",
            Instant.parse("2035-04-03T10:00:00Z"),
            new BigDecimal("500.0000"), BigDecimal.ZERO, BigDecimal.ZERO,
            new BigDecimal("500.0000"), BigDecimal.ZERO);
        insertSaleItem(cancelledSale, productId, "RPT-SKU-" + tag, "Widget",
            new BigDecimal("20.0000"), new BigDecimal("25.0000"), new BigDecimal("10.0000"),
            new BigDecimal("500.0000"), BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("500.0000"));

        // Return 1 (COMPLETED): qty 1 RESTOCK (value 24.75) + two partial refunds (10.00 + 14.75 = 24.75)
        Long ret1 = insertReturn(sale1, userId, "RET-RPT-1-" + tag, "COMPLETED",
            new BigDecimal("24.7500"), Instant.parse("2035-04-04T12:00:00Z"));
        insertReturnItem(ret1, saleItem1, productId, new BigDecimal("1.0000"), "RESTOCK", new BigDecimal("24.7500"));
        insertRefund(ret1, userId, "RF-RPT-1A-" + tag, new BigDecimal("10.0000"), Instant.parse("2035-04-04T12:30:00Z"));
        insertRefund(ret1, userId, "RF-RPT-1B-" + tag, new BigDecimal("14.7500"), Instant.parse("2035-04-04T13:00:00Z"));

        // Return 2 (COMPLETED): qty 1 DO_NOT_RESTOCK (value 24.75, COGS NOT recovered)
        Long ret2 = insertReturn(sale1, userId, "RET-RPT-2-" + tag, "COMPLETED",
            new BigDecimal("24.7500"), Instant.parse("2035-04-05T12:00:00Z"));
        insertReturnItem(ret2, saleItem1, productId, new BigDecimal("1.0000"), "DO_NOT_RESTOCK", new BigDecimal("24.7500"));

        // Return 3 (CANCELLED): must be excluded
        Long cancelledRet = insertReturn(sale1, userId, "RET-RPT-C-" + tag, "CANCELLED",
            new BigDecimal("49.5000"), Instant.parse("2035-04-06T12:00:00Z"));
        insertReturnItem(cancelledRet, saleItem1, productId, new BigDecimal("2.0000"), "RESTOCK", new BigDecimal("49.5000"));

        SalesAndReturnsSummary summary = repository.fetchSalesAndReturnsSummary(start, endExclusive);
        assertEquals(new BigDecimal("99.0000"), summary.totalGrossSales());
        assertEquals(new BigDecimal("49.5000"), summary.totalReturnsCredited());
        assertEquals(1L, summary.completedSalesCount());

        // GrossRevExTax = 100 - 10 = 90.0000; GrossCogs = 4 * 10 = 40.0000
        // ReturnedRevExTax = (90 * 1 / 4) + (90 * 1 / 4) = 22.5000 + 22.5000 = 45.0000
        // RestockedCogs = 1 * 10 = 10.0000 (DO_NOT_RESTOCK does not recover COGS)
        GrossProfitTotals gp = repository.fetchGrossProfitTotals(start, endExclusive, categoryId);
        assertEquals(new BigDecimal("90.0000"), gp.grossRevenueExTax());
        assertEquals(new BigDecimal("45.0000"), gp.returnedRevenueExTax());
        assertEquals(new BigDecimal("40.0000"), gp.grossCogs());
        assertEquals(new BigDecimal("10.0000"), gp.restockedCogs());

        // Verify hourly buckets capture both refunds without multiplying sales or return totals
        List<TimeBucketSalesMetrics> buckets = repository.fetchHourlySalesAndReturns(start, endExclusive);
        BigDecimal totalRefunds = buckets.stream()
            .map(TimeBucketSalesMetrics::refundsPaid)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("24.7500"), totalRefunds);
    }

    @Test
    void countsMissingInventoryBalanceAsOutOfStockAndFiltersOutstandingPurchaseOrders() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long userId = insertUser("rpt_inv_" + tag);
        Long supplierId = insertSupplier("RptSup_" + tag);

        LiveInventorySnapshot beforeInv = repository.fetchLiveInventorySnapshot();
        OutstandingPurchaseOrderSnapshot beforePo = repository.fetchOutstandingPurchaseOrderSnapshot();

        // Product with NO inventory_balances row -> outOfStock +1, lowStock +1, valuation +0
        insertProduct(null, "RPT-NOBAL-" + tag, "No Balance " + tag,
            new BigDecimal("15.0000"), new BigDecimal("30.0000"), new BigDecimal("5.0000"));

        // Product with balance 10 (reorder 5) -> valuation +100, neither low nor out of stock
        Long inStockProd = insertProduct(null, "RPT-OK-" + tag, "In Stock " + tag,
            new BigDecimal("10.0000"), new BigDecimal("20.0000"), new BigDecimal("5.0000"));
        insertInventoryBalance(inStockProd, new BigDecimal("10.0000"), BigDecimal.ZERO);

        LiveInventorySnapshot afterInv = repository.fetchLiveInventorySnapshot();
        assertEquals(beforeInv.inventoryValuation().add(new BigDecimal("100.0000")), afterInv.inventoryValuation());
        assertEquals(beforeInv.lowStockCount() + 1, afterInv.lowStockCount());
        assertEquals(beforeInv.outOfStockCount() + 1, afterInv.outOfStockCount());

        // POs: SUBMITTED (200), PARTIALLY_RECEIVED (300), DRAFT (999), RECEIVED (888), CANCELLED (777)
        insertPo(supplierId, userId, "PO-SUB-" + tag, "SUBMITTED", LocalDate.of(2035, 4, 2), new BigDecimal("200.0000"));
        insertPo(supplierId, userId, "PO-PR-" + tag, "PARTIALLY_RECEIVED", LocalDate.of(2035, 4, 2), new BigDecimal("300.0000"));
        insertPo(supplierId, userId, "PO-DRF-" + tag, "DRAFT", LocalDate.of(2035, 4, 2), new BigDecimal("999.0000"));
        insertPo(supplierId, userId, "PO-RCV-" + tag, "RECEIVED", LocalDate.of(2035, 4, 2), new BigDecimal("888.0000"));
        insertPo(supplierId, userId, "PO-CNC-" + tag, "CANCELLED", LocalDate.of(2035, 4, 2), new BigDecimal("777.0000"));

        OutstandingPurchaseOrderSnapshot afterPo = repository.fetchOutstandingPurchaseOrderSnapshot();
        assertEquals(beforePo.outstandingCount() + 2, afterPo.outstandingCount());
        assertEquals(beforePo.outstandingValue().add(new BigDecimal("500.0000")), afterPo.outstandingValue());
    }

    @Test
    void bucketsLateNightUtcTimestampIntoNextLocalDayForColomboTimezone() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long userId = insertUser("rpt_tz_" + tag);

        // 2035-06-15T18:45:00Z = 2035-06-16 00:15:00 in Asia/Colombo (+05:30)
        insertSale(userId, "INV-TZ-" + tag, "COMPLETED", "PAID",
            Instant.parse("2035-06-15T18:45:00Z"),
            new BigDecimal("50.0000"), BigDecimal.ZERO, BigDecimal.ZERO,
            new BigDecimal("50.0000"), new BigDecimal("50.0000"));

        List<TimeBucketSalesMetrics> buckets = repository.fetchHourlySalesAndReturns(
            Instant.parse("2035-06-15T00:00:00Z"), Instant.parse("2035-06-16T00:00:00Z")
        );
        assertEquals(1, buckets.size());
        assertEquals("2035-06-15", periodGenerator.bucketKeyFor(buckets.get(0).bucketInstant(), ZoneId.of("UTC"), TrendGranularity.DAY));
        assertEquals("2035-06-16", periodGenerator.bucketKeyFor(buckets.get(0).bucketInstant(), ZoneId.of("Asia/Colombo"), TrendGranularity.DAY));

        List<RecentTransactionResponse> recent = repository.fetchRecentTransactions(5);
        assertTrue(recent.stream().anyMatch(tx -> ("INV-TZ-" + tag).equals(tx.referenceNumber())));
    }

    private Long insertUser(String username) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO users (username, email, password_hash, first_name, is_active)
            VALUES (:u, :e, 'hash', 'Test', TRUE)
            """, new MapSqlParameterSource("u", username).addValue("e", username + "@test.local"), kh);
        return kh.getKey().longValue();
    }

    private Long insertCategory(String name) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO categories (name, is_active) VALUES (:n, TRUE)",
            new MapSqlParameterSource("n", name), kh);
        return kh.getKey().longValue();
    }

    private Long insertProduct(Long categoryId, String sku, String name, BigDecimal cost, BigDecimal sell, BigDecimal reorder) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO products (category_id, sku, name, cost_price, selling_price, reorder_level, unit, is_active)
            VALUES (:cat, :sku, :name, :cost, :sell, :reorder, 'unit', TRUE)
            """, new MapSqlParameterSource()
            .addValue("cat", categoryId)
            .addValue("sku", sku)
            .addValue("name", name)
            .addValue("cost", cost)
            .addValue("sell", sell)
            .addValue("reorder", reorder), kh);
        return kh.getKey().longValue();
    }

    private void insertInventoryBalance(Long productId, BigDecimal onHand, BigDecimal reserved) {
        jdbc.update("""
            INSERT INTO inventory_balances (product_id, quantity_on_hand, quantity_reserved)
            VALUES (:p, :q, :r)
            """, new MapSqlParameterSource("p", productId).addValue("q", onHand).addValue("r", reserved));
    }

    private Long insertSupplier(String name) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO suppliers (name, normalized_name, is_active)
            VALUES (:n, :nn, TRUE)
            """, new MapSqlParameterSource("n", name).addValue("nn", name.toLowerCase()), kh);
        return kh.getKey().longValue();
    }

    private Long insertPo(Long supplierId, Long userId, String orderNumber, String status, LocalDate orderDate, BigDecimal total) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO purchase_orders (supplier_id, created_by, order_number, status, order_date, subtotal, tax_amount, total_amount)
            VALUES (:sup, :u, :num, :st, :dt, :tot, 0.0000, :tot)
            """, new MapSqlParameterSource()
            .addValue("sup", supplierId)
            .addValue("u", userId)
            .addValue("num", orderNumber)
            .addValue("st", status)
            .addValue("dt", Date.valueOf(orderDate))
            .addValue("tot", total), kh);
        return kh.getKey().longValue();
    }

    private Long insertSale(Long userId, String invoice, String status, String payStatus, Instant saleDate,
                            BigDecimal sub, BigDecimal disc, BigDecimal tax, BigDecimal total, BigDecimal paid) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO sales (cashier_id, invoice_number, status, payment_status, sale_date,
                subtotal, discount_amount, tax_amount, total_amount, amount_paid, currency_code, business_name_snapshot)
            VALUES (:u, :inv, :st, :pst, :dt, :sub, :disc, :tax, :tot, :paid, 'USD', 'SmartStock')
            """, new MapSqlParameterSource()
            .addValue("u", userId).addValue("inv", invoice).addValue("st", status).addValue("pst", payStatus)
            .addValue("dt", Timestamp.from(saleDate)).addValue("sub", sub).addValue("disc", disc)
            .addValue("tax", tax).addValue("tot", total).addValue("paid", paid), kh);
        return kh.getKey().longValue();
    }

    private Long insertSaleItem(Long saleId, Long productId, String sku, String name, BigDecimal qty,
                                BigDecimal unitPrice, BigDecimal costPrice, BigDecimal sub,
                                BigDecimal disc, BigDecimal tax, BigDecimal total) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO sale_items (sale_id, product_id, product_sku_snapshot, product_name_snapshot,
                quantity, unit_price, cost_price, discount_rate, tax_rate, line_subtotal, discount_amount, tax_amount, line_total)
            VALUES (:s, :p, :sku, :name, :q, :up, :cp, 0, 0, :sub, :disc, :tax, :tot)
            """, new MapSqlParameterSource()
            .addValue("s", saleId).addValue("p", productId).addValue("sku", sku).addValue("name", name)
            .addValue("q", qty).addValue("up", unitPrice).addValue("cp", costPrice)
            .addValue("sub", sub).addValue("disc", disc).addValue("tax", tax).addValue("tot", total), kh);
        return kh.getKey().longValue();
    }

    private Long insertReturn(Long saleId, Long userId, String returnNumber, String status,
                              BigDecimal value, Instant returnedAt) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO sales_returns (sale_id, processed_by, return_number, status, reason, return_value_amount, returned_at)
            VALUES (:s, :u, :num, :st, 'Test reason', :val, :dt)
            """, new MapSqlParameterSource()
            .addValue("s", saleId).addValue("u", userId).addValue("num", returnNumber)
            .addValue("st", status).addValue("val", value).addValue("dt", Timestamp.from(returnedAt)), kh);
        return kh.getKey().longValue();
    }

    private void insertReturnItem(Long returnId, Long saleItemId, Long productId,
                                  BigDecimal qty, String disposition, BigDecimal value) {
        Integer hasLegacyRefundCol = jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'sales_return_items' AND column_name = 'refund_amount'
            """, new MapSqlParameterSource(), Integer.class);
        if (hasLegacyRefundCol != null && hasLegacyRefundCol > 0) {
            jdbc.update("""
                INSERT INTO sales_return_items (sales_return_id, sale_item_id, product_id, quantity, disposition, return_value_amount, refund_amount)
                VALUES (:r, :si, :p, :q, :d, :v, :v)
                """, new MapSqlParameterSource()
                .addValue("r", returnId).addValue("si", saleItemId).addValue("p", productId)
                .addValue("q", qty).addValue("d", disposition).addValue("v", value));
        } else {
            jdbc.update("""
                INSERT INTO sales_return_items (sales_return_id, sale_item_id, product_id, quantity, disposition, return_value_amount)
                VALUES (:r, :si, :p, :q, :d, :v)
                """, new MapSqlParameterSource()
                .addValue("r", returnId).addValue("si", saleItemId).addValue("p", productId)
                .addValue("q", qty).addValue("d", disposition).addValue("v", value));
        }
    }

    private void insertRefund(Long returnId, Long userId, String refundNumber, BigDecimal amount, Instant refundedAt) {
        jdbc.update("""
            INSERT INTO sales_return_refunds (sales_return_id, processed_by, refund_number, payment_method,
                amount, idempotency_key, request_hash, refunded_at)
            VALUES (:r, :u, :num, 'CASH', :amt, :key, REPEAT('a', 64), :dt)
            """, new MapSqlParameterSource()
            .addValue("r", returnId).addValue("u", userId).addValue("num", refundNumber)
            .addValue("amt", amount).addValue("key", "idem-" + refundNumber)
            .addValue("dt", Timestamp.from(refundedAt)));
    }
}
