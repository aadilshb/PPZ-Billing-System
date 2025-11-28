package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.Purchase;
import com.ppzpulse.model.PurchaseItem;
import com.ppzpulse.model.PurchaseSummary;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import java.sql.*;

public class PurchaseDao {

    public void insertHeader(Connection c, Purchase p) throws SQLException {
    String sql = """
        INSERT INTO purchases (
            supplier_id, invoice_no, invoice_date, supplier_state_code,
            gst_mode, taxable_amount, cgst_amount, sgst_amount, igst_amount, utgst_amount,
            round_off, grand_total, notes, payment_status
        )
        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
    """;
    try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
        ps.setInt(1, p.getSupplierId());
        ps.setString(2, p.getInvoiceNo());
        ps.setString(3, p.getInvoiceDate().toString());
        ps.setString(4, p.getSupplierStateCode());
        ps.setString(5, p.getGstMode());                // ✅ add gst_mode
        ps.setDouble(6, p.getTaxableAmount());
        ps.setDouble(7, p.getCgstAmount());
        ps.setDouble(8, p.getSgstAmount());
        ps.setDouble(9, p.getIgstAmount());
        ps.setDouble(10, p.getUtgstAmount());
        ps.setDouble(11, p.getRoundOff());
        ps.setDouble(12, p.getGrandTotal());
        ps.setString(13, p.getNotes());
        ps.setString(14, p.getPaymentStatus());         // already there
        ps.executeUpdate();

        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) p.setId(keys.getInt(1));
        }
    }
}


    public void insertItem(Connection c, int purchaseId, PurchaseItem it) throws SQLException {
        String sql = """
            INSERT INTO purchase_items (purchase_id, product_id, description, hsn_code,
                                        qty, unit_cost, discount_amount, gst_rate, taxable_value,
                                        cgst_rate, sgst_rate, igst_rate, utgst_rate,
                                        cgst_amount, sgst_amount, igst_amount, utgst_amount,
                                        line_total)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, purchaseId);
            ps.setInt(2, it.getProductId());
            ps.setString(3, it.getDescription());
            ps.setString(4, it.getHsnCode());
            ps.setDouble(5, it.getQty());
            ps.setDouble(6, it.getUnitCost());
            ps.setDouble(7, it.getDiscountAmount());
            ps.setDouble(8, it.getGstRate());
            ps.setDouble(9, it.getTaxableValue());
            ps.setDouble(10, it.getCgstRate());
            ps.setDouble(11, it.getSgstRate());
            ps.setDouble(12, it.getIgstRate());
            ps.setDouble(13, it.getUtgstRate());
            ps.setDouble(14, it.getCgstAmount());
            ps.setDouble(15, it.getSgstAmount());
            ps.setDouble(16, it.getIgstAmount());
            ps.setDouble(17, it.getUtgstAmount());
            ps.setDouble(18, it.getLineTotal());
            ps.executeUpdate();
        }
    }
    
    /**
	 * Find purchases with optional filters and status support.
	 * statusFilter: "ACTIVE" | "CANCELLED" | "ALL"
	 */
	public List<PurchaseSummary> findByFilters(Integer supplierId, LocalDate from, LocalDate to, String statusFilter) {
	    StringBuilder sb = new StringBuilder("""
	        SELECT p.id, s.name AS supplier_name, p.invoice_no, p.invoice_date,
	               p.taxable_amount, p.cgst_amount, p.sgst_amount, p.igst_amount, p.utgst_amount, p.grand_total, p.notes,
	               COALESCE(p.status,'ACTIVE') AS status,
	               COALESCE(p.cancel_reason,'') AS cancel_reason
	        FROM purchases p
	        JOIN suppliers s ON s.id = p.supplier_id
	        WHERE 1=1
	        """);
	    List<Object> params = new ArrayList<>();
	
	    // status filter
	    if (statusFilter == null || statusFilter.isBlank() || "ACTIVE".equalsIgnoreCase(statusFilter)) {
	        sb.append(" AND COALESCE(p.status,'ACTIVE') = 'ACTIVE' ");
	    } else if ("CANCELLED".equalsIgnoreCase(statusFilter)) {
	        sb.append(" AND COALESCE(p.status,'ACTIVE') = 'CANCELLED' ");
	    } else if ("ALL".equalsIgnoreCase(statusFilter)) {
	        // no-op: include all
	    } else {
	        // unknown value -> default to ACTIVE
	        sb.append(" AND COALESCE(p.status,'ACTIVE') = 'ACTIVE' ");
	    }
	
	    if (supplierId != null) { sb.append(" AND p.supplier_id = ?"); params.add(supplierId); }
	    if (from != null)       { sb.append(" AND date(p.invoice_date) >= date(?)"); params.add(from.toString()); }
	    if (to != null)         { sb.append(" AND date(p.invoice_date) <= date(?)"); params.add(to.toString()); }
	    sb.append(" ORDER BY p.invoice_date DESC, p.id DESC");
	
	    List<PurchaseSummary> out = new ArrayList<>();
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(sb.toString())) {
	        for (int i=0;i<params.size();i++) ps.setObject(i+1, params.get(i));
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                PurchaseSummary x = new PurchaseSummary();
	                x.setId(rs.getInt("id"));
	                x.setSupplierName(rs.getString("supplier_name"));
	                x.setInvoiceNo(rs.getString("invoice_no"));
	                x.setInvoiceDate(LocalDate.parse(rs.getString("invoice_date")));
	                x.setTaxableAmount(rs.getDouble("taxable_amount"));
	                x.setCgstAmount(rs.getDouble("cgst_amount"));
	                x.setSgstAmount(rs.getDouble("sgst_amount"));
	                x.setIgstAmount(rs.getDouble("igst_amount"));
	                x.setUtgstAmount(rs.getDouble("utgst_amount"));
	                x.setGrandTotal(rs.getDouble("grand_total"));
	                x.setNotes(rs.getString("notes"));
	                x.setStatus(rs.getString("status")); // <- expose status to UI
	                x.setCancelReason(rs.getString("cancel_reason")); // <- expose cancel reason
	                out.add(x);
	            }
	        }
	    } catch (SQLException e) {
	        throw new RuntimeException("Load purchases failed", e);
	    }
	    return out;
	}
	
	/**
	 * Backward-compatible adapter: keep old signature (defaults to ACTIVE)
	 */
	public List<PurchaseSummary> findByFilters(Integer supplierId, LocalDate from, LocalDate to) {
	    return findByFilters(supplierId, from, to, "ACTIVE");
	}

    // NEW: load items for one purchase
    public List<PurchaseItem> findItems(int purchaseId) {
        String sql = """
            SELECT id, purchase_id, product_id, description, hsn_code, qty, unit_cost, discount_amount, gst_rate,
                   taxable_value, cgst_rate, sgst_rate, igst_rate, utgst_rate, cgst_amount, sgst_amount, igst_amount,
                   utgst_amount, line_total
            FROM purchase_items WHERE purchase_id = ? ORDER BY id
            """;
        List<PurchaseItem> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, purchaseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PurchaseItem it = new PurchaseItem();
                    it.setId(rs.getInt("id"));
                    it.setPurchaseId(rs.getInt("purchase_id"));
                    it.setProductId(rs.getInt("product_id"));
                    it.setDescription(rs.getString("description"));
                    it.setHsnCode(rs.getString("hsn_code"));
                    it.setQty(rs.getDouble("qty"));
                    it.setUnitCost(rs.getDouble("unit_cost"));
                    it.setDiscountAmount(rs.getDouble("discount_amount"));
                    it.setGstRate(rs.getDouble("gst_rate"));
                    it.setTaxableValue(rs.getDouble("taxable_value"));
                    it.setCgstRate(rs.getDouble("cgst_rate"));
                    it.setSgstRate(rs.getDouble("sgst_rate"));
                    it.setIgstRate(rs.getDouble("igst_rate"));
                    it.setUtgstRate(rs.getDouble("utgst_rate"));
                    it.setCgstAmount(rs.getDouble("cgst_amount"));
                    it.setSgstAmount(rs.getDouble("sgst_amount"));
                    it.setIgstAmount(rs.getDouble("igst_amount"));
                    it.setUtgstAmount(rs.getDouble("utgst_amount"));
                    it.setLineTotal(rs.getDouble("line_total"));
                    out.add(it);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Load purchase items failed", e);
        }
        return out;
    }
    
    public double totalByDate(LocalDate date) {
        // Only include ACTIVE purchases (exclude CANCELLED)
        String sql = "SELECT COALESCE(SUM(grand_total),0) FROM purchases WHERE date(invoice_date)=date(?) AND COALESCE(status,'ACTIVE')='ACTIVE'";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, date.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load purchases total", e);
        }
    }

}
