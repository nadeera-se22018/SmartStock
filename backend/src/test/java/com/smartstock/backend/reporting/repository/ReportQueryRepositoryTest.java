package com.smartstock.backend.reporting.repository;

import com.smartstock.backend.inventory.entity.StockMovementType;
import com.smartstock.backend.purchasing.dto.PurchaseStatus;
import com.smartstock.backend.reporting.dto.common.DateRangeCriteria;
import com.smartstock.backend.reporting.dto.common.StockStatus;
import com.smartstock.backend.reporting.dto.common.StockStatusFilter;
import com.smartstock.backend.reporting.dto.report.InventoryStockCriteria;
import com.smartstock.backend.reporting.dto.report.InventoryStockRowResponse;
import com.smartstock.backend.reporting.dto.report.LowStockCriteria;
import com.smartstock.backend.reporting.dto.report.LowStockProductRowResponse;
import com.smartstock.backend.reporting.dto.report.ProductSalesCriteria;
import com.smartstock.backend.reporting.dto.report.ProductSalesRowResponse;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryCriteria;
import com.smartstock.backend.reporting.dto.report.PurchaseHistoryRowResponse;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportCriteria;
import com.smartstock.backend.reporting.dto.report.SalesReturnReportRowResponse;
import com.smartstock.backend.reporting.dto.report.StockMovementReportCriteria;
import com.smartstock.backend.reporting.dto.report.StockMovementReportRowResponse;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionCriteria;
import com.smartstock.backend.reporting.dto.report.SupplierTransactionRowResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
    "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "jwt.expiration-ms=3600000",
    "spring.kafka.listener.auto-startup=false"
})
@Transactional
class ReportQueryRepositoryTest {

    @Autowired private SalesReportQueryRepository salesRepo;
    @Autowired private InventoryReportQueryRepository inventoryRepo;
    @Autowired private PurchasingReportQueryRepository purchasingRepo;
    @Autowired private StockMovementReportQueryRepository movementRepo;
    @Autowired private NamedParameterJdbcTemplate jdbc;

    @Test
    void productSalesAndSalesReturnsReportsPreventJoinFanOutAcrossMultipleRefunds() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long userId = insertUser("rep_s_" + tag);
        Long prodId = insertProduct("REP-P-" + tag, "Coffee " + tag,
            new BigDecimal("5.0000"), new BigDecimal("12.0000"), new BigDecimal("4.0000"));

        DateRangeCriteria range = new DateRangeCriteria(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), ZoneOffset.UTC,
            Instant.parse("2035-05-01T00:00:00Z"), Instant.parse("2035-05-11T00:00:00Z")
        );

        Long saleId = insertSale(userId, "INV-REP-" + tag, "PARTIALLY_RETURNED",
            Instant.parse("2035-05-02T10:00:00Z"),
            new BigDecimal("60.0000"), BigDecimal.ZERO, new BigDecimal("6.0000"), new BigDecimal("66.0000"));
        Long saleItemId = insertSaleItem(saleId, prodId, "REP-P-" + tag, "Coffee",
            new BigDecimal("5.0000"), new BigDecimal("12.0000"), new BigDecimal("5.0000"),
            new BigDecimal("60.0000"), BigDecimal.ZERO, new BigDecimal("6.0000"), new BigDecimal("66.0000"));

        Long returnId = insertReturn(saleId, userId, "RET-REP-" + tag,
            new BigDecimal("26.4000"), Instant.parse("2035-05-03T10:00:00Z"));
        insertReturnItem(returnId, saleItemId, prodId, new BigDecimal("2.0000"), "RESTOCK", new BigDecimal("26.4000"));
        // Two partial refunds on the same return
        insertRefund(returnId, userId, "RF-A-" + tag, new BigDecimal("10.0000"), Instant.parse("2035-05-03T11:00:00Z"));
        insertRefund(returnId, userId, "RF-B-" + tag, new BigDecimal("6.4000"), Instant.parse("2035-05-03T12:00:00Z"));

        ProductSalesCriteria psCriteria = new ProductSalesCriteria(
            range.from(), range.to(), "UTC", null, prodId, null, 0, 20, "netSales,desc"
        );
        List<ProductSalesRowResponse> psRows = salesRepo.findProductSales(
            range, psCriteria, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "netSales"))
        );
        assertEquals(1, psRows.size());
        ProductSalesRowResponse ps = psRows.get(0);
        assertEquals(new BigDecimal("5.0000"), ps.unitsSold());
        assertEquals(new BigDecimal("2.0000"), ps.unitsReturned());
        assertEquals(new BigDecimal("3.0000"), ps.netUnitsSold());
        assertEquals(new BigDecimal("39.6000"), ps.netSales());
        // grossCogs = 25, restockedCogs = 10 -> estimatedCogs = 15; netRevExTax = 60 - 24 = 36 -> grossProfit = 21
        assertEquals(new BigDecimal("15.0000"), ps.estimatedCogs());
        assertEquals(new BigDecimal("21.0000"), ps.grossProfitEstimate());

        SalesReturnReportCriteria srCriteria = new SalesReturnReportCriteria(
            range.from(), range.to(), "UTC", userId, null, "RET-REP-" + tag, 0, 20, "returnedAt,desc"
        );
        List<SalesReturnReportRowResponse> srRows = salesRepo.findSalesReturns(
            range, srCriteria, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "returnedAt"))
        );
        assertEquals(1, srRows.size());
        SalesReturnReportRowResponse sr = srRows.get(0);
        assertEquals(new BigDecimal("2.0000"), sr.totalReturnedQuantity());
        assertEquals(new BigDecimal("2.0000"), sr.restockedQuantity());
        assertEquals(new BigDecimal("16.4000"), sr.refundedAmount());
        assertEquals(new BigDecimal("10.0000"), sr.unrefundedCredit());
    }

    @Test
    void inventoryPurchasingAndStockMovementReportsReturnAccurateProjections() {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Long userId = insertUser("rep_ops_" + tag);
        Long prodId = insertProduct("REP-LOW-" + tag, "Tea " + tag,
            new BigDecimal("4.0000"), new BigDecimal("8.0000"), new BigDecimal("10.0000"));
        Long supId = insertSupplier("RepSup_" + tag);

        // No inventory_balances row -> OUT_OF_STOCK with shortfall 10.0000 and reorder cost 40.0000
        InventoryStockCriteria invCriteria = new InventoryStockCriteria(
            null, "REP-LOW-" + tag, StockStatusFilter.OUT_OF_STOCK, true, 0, 20, "sku,asc"
        );
        List<InventoryStockRowResponse> invRows = inventoryRepo.findInventoryStock(
            invCriteria, PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "sku"))
        );
        assertEquals(1, invRows.size());
        assertEquals(StockStatus.OUT_OF_STOCK, invRows.get(0).stockStatus());
        assertEquals(new BigDecimal("0.0000"), invRows.get(0).quantityOnHand());

        LowStockCriteria lowCriteria = new LowStockCriteria(null, "REP-LOW-" + tag, true, 0, 20, "shortfallQuantity,desc");
        List<LowStockProductRowResponse> lowRows = inventoryRepo.findLowStockProducts(
            lowCriteria, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "shortfallQuantity"))
        );
        assertEquals(1, lowRows.size());
        assertEquals(new BigDecimal("10.0000"), lowRows.get(0).shortfallQuantity());
        assertEquals(new BigDecimal("40.0000"), lowRows.get(0).estimatedReorderCost());

        // Purchase orders: 1 SUBMITTED (150), 1 CANCELLED (90)
        insertPo(supId, userId, "PO-OK-" + tag, "SUBMITTED", LocalDate.of(2035, 5, 2), new BigDecimal("150.0000"));
        insertPo(supId, userId, "PO-CX-" + tag, "CANCELLED", LocalDate.of(2035, 5, 3), new BigDecimal("90.0000"));

        PurchaseHistoryCriteria phDefault = new PurchaseHistoryCriteria(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), supId, null, 0, 20, "orderDate,desc"
        );
        List<PurchaseHistoryRowResponse> phDefaultRows = purchasingRepo.findPurchaseHistory(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), phDefault,
            PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "orderDate"))
        );
        assertEquals(1, phDefaultRows.size());
        assertEquals("SUBMITTED", phDefaultRows.get(0).status());

        PurchaseHistoryCriteria phCancelled = new PurchaseHistoryCriteria(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), supId, PurchaseStatus.CANCELLED, 0, 20, "orderDate,desc"
        );
        assertEquals(1L, purchasingRepo.countPurchaseHistory(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), phCancelled
        ));

        SupplierTransactionCriteria stCriteria = new SupplierTransactionCriteria(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), supId, true, 0, 20, "totalOrderedAmount,desc"
        );
        List<SupplierTransactionRowResponse> stRows = purchasingRepo.findSupplierTransactions(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), stCriteria,
            PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "totalOrderedAmount"))
        );
        assertEquals(1, stRows.size());
        assertEquals(2L, stRows.get(0).totalOrderCount());
        assertEquals(1L, stRows.get(0).cancelledOrderCount());
        assertEquals(new BigDecimal("150.0000"), stRows.get(0).totalOrderedAmount());
        assertEquals(new BigDecimal("150.0000"), stRows.get(0).outstandingAmount());

        // Stock movement
        jdbc.update("""
            INSERT INTO stock_movements (product_id, performed_by, movement_type, quantity, quantity_before, quantity_after,
                reference_type, reference_id, reason, idempotency_key, request_hash, created_at)
            VALUES (:p, :u, 'ADJUSTMENT_IN', 3.0000, 0.0000, 3.0000, 'ADJUSTMENT', NULL, 'Count', :k, REPEAT('b', 64), :dt)
            """, new MapSqlParameterSource()
            .addValue("p", prodId).addValue("u", userId).addValue("k", "mv-" + tag)
            .addValue("dt", Timestamp.from(Instant.parse("2035-05-04T09:00:00Z"))));

        DateRangeCriteria mvRange = new DateRangeCriteria(
            LocalDate.of(2035, 5, 1), LocalDate.of(2035, 5, 10), ZoneOffset.UTC,
            Instant.parse("2035-05-01T00:00:00Z"), Instant.parse("2035-05-11T00:00:00Z")
        );
        StockMovementReportCriteria mvCriteria = new StockMovementReportCriteria(
            mvRange.from(), mvRange.to(), "UTC", prodId, StockMovementType.ADJUSTMENT_IN, userId, 0, 20, "createdAt,desc"
        );
        List<StockMovementReportRowResponse> mvRows = movementRepo.findStockMovements(
            mvRange, mvCriteria, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        assertEquals(1, mvRows.size());
        assertEquals(new BigDecimal("3.0000"), mvRows.get(0).quantity());
    }

    private Long insertUser(String username) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO users (username, email, password_hash, first_name, is_active)
            VALUES (:u, :e, 'hash', 'Test', TRUE)
            """, new MapSqlParameterSource("u", username).addValue("e", username + "@test.local"), kh);
        return kh.getKey().longValue();
    }

    private Long insertProduct(String sku, String name, BigDecimal cost, BigDecimal sell, BigDecimal reorder) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO products (sku, name, cost_price, selling_price, reorder_level, unit, is_active)
            VALUES (:sku, :name, :cost, :sell, :reorder, 'unit', TRUE)
            """, new MapSqlParameterSource()
            .addValue("sku", sku).addValue("name", name)
            .addValue("cost", cost).addValue("sell", sell).addValue("reorder", reorder), kh);
        return kh.getKey().longValue();
    }

    private Long insertSupplier(String name) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO suppliers (name, normalized_name, is_active) VALUES (:n, :nn, TRUE)",
            new MapSqlParameterSource("n", name).addValue("nn", name.toLowerCase()), kh);
        return kh.getKey().longValue();
    }

    private Long insertPo(Long supplierId, Long userId, String orderNumber, String status, LocalDate orderDate, BigDecimal total) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO purchase_orders (supplier_id, created_by, order_number, status, order_date, subtotal, tax_amount, total_amount)
            VALUES (:sup, :u, :num, :st, :dt, :tot, 0.0000, :tot)
            """, new MapSqlParameterSource()
            .addValue("sup", supplierId).addValue("u", userId).addValue("num", orderNumber)
            .addValue("st", status).addValue("dt", Date.valueOf(orderDate)).addValue("tot", total), kh);
        return kh.getKey().longValue();
    }

    private Long insertSale(Long userId, String invoice, String status, Instant saleDate,
                            BigDecimal sub, BigDecimal disc, BigDecimal tax, BigDecimal total) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO sales (cashier_id, invoice_number, status, payment_status, sale_date,
                subtotal, discount_amount, tax_amount, total_amount, amount_paid, currency_code, business_name_snapshot)
            VALUES (:u, :inv, :st, 'PAID', :dt, :sub, :disc, :tax, :tot, :tot, 'USD', 'SmartStock')
            """, new MapSqlParameterSource()
            .addValue("u", userId).addValue("inv", invoice).addValue("st", status)
            .addValue("dt", Timestamp.from(saleDate)).addValue("sub", sub).addValue("disc", disc)
            .addValue("tax", tax).addValue("tot", total), kh);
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

    private Long insertReturn(Long saleId, Long userId, String returnNumber, BigDecimal value, Instant returnedAt) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
            INSERT INTO sales_returns (sale_id, processed_by, return_number, status, reason, return_value_amount, returned_at)
            VALUES (:s, :u, :num, 'COMPLETED', 'Damaged', :val, :dt)
            """, new MapSqlParameterSource()
            .addValue("s", saleId).addValue("u", userId).addValue("num", returnNumber)
            .addValue("val", value).addValue("dt", Timestamp.from(returnedAt)), kh);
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
