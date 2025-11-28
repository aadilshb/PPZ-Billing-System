package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.Sale;
import com.ppzpulse.model.SaleItem;
import com.ppzpulse.model.SaleSummary;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import java.sql.*;

public class SaleDao {

    public void insertHeader(Connection c, Sale s) throws SQLException {
    	String sql = """
    		    INSERT INTO sales (
    		        customer_id, invoice_no, invoice_date, invoice_time,
    		        billing_name, billing_address, billing_gstin, billing_phone, billing_state_code,
    		        gst_mode, taxable_amount, cgst_amount, sgst_amount, igst_amount, utgst_amount,
    		        round_off, grand_total, payment_mode, payment_status,
    		        shipto_name, shipto_address, shipto_state_code, shipto_phone, status
    		    )
    		    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
    		    """;

        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (s.getCustomerId() == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, s.getCustomerId());
            ps.setString(2, s.getInvoiceNo());
            ps.setString(3, s.getInvoiceDate().toString());
            // invoice_time: store ISO datetime string or NULL
            if (s.getInvoiceTime() == null) ps.setNull(4, Types.VARCHAR); else ps.setString(4, s.getInvoiceTime().toString());

            ps.setString(5, s.getBillingName());
            ps.setString(6, s.getBillingAddress());
            ps.setString(7, s.getBillingGstin());
            ps.setString(8, s.getBillingPhone());
            ps.setString(9, s.getBillingStateCode());
            ps.setString(10, s.getGstMode());
            ps.setDouble(11, s.getTaxableAmount());
            ps.setDouble(12, s.getCgstAmount());
            ps.setDouble(13, s.getSgstAmount());
            ps.setDouble(14, s.getIgstAmount());
            ps.setDouble(15, s.getUtgstAmount());
            ps.setDouble(16, s.getRoundOff());
            ps.setDouble(17, s.getGrandTotal());
            ps.setString(18, s.getPaymentMode());
            ps.setString(19, s.getPaymentStatus());
            ps.setString(20, s.getShiptoName());
            ps.setString(21, s.getShiptoAddress());
            ps.setString(22, s.getShiptoStateCode());
            ps.setString(23, s.getShiptoPhone());
            ps.setString(24, "ACTIVE"); // default new sale is ACTIVE
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) s.setId(keys.getInt(1));
            }
        }
    }

    public void insertItem(Connection c, int saleId, SaleItem it) throws SQLException {
        String sql = """
            INSERT INTO sale_items (sale_id, product_id, description, hsn_code, qty, unit_price, discount_amount, gst_rate,
                                    taxable_value, cgst_rate, sgst_rate, igst_rate, utgst_rate,
                                    cgst_amount, sgst_amount, igst_amount, utgst_amount, line_total)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, saleId);
            if (it.getProductId() == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, it.getProductId());
            ps.setString(3, it.getDescription());
            ps.setString(4, it.getHsnCode());
            ps.setDouble(5, it.getQty());
            ps.setDouble(6, it.getUnitPrice());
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

    // --- NEW: list sales with optional filters ---
	public List<SaleSummary> findByFilters(Integer customerId, LocalDate from, LocalDate to, String statusFilter) {
	    StringBuilder sb = new StringBuilder("""
	        SELECT s.id, COALESCE(c.name,'Cash Customer') AS customer_name, s.invoice_no, s.invoice_date,
	               s.taxable_amount, s.cgst_amount, s.sgst_amount, s.igst_amount, s.utgst_amount, s.grand_total, s.payment_mode,
	               COALESCE(s.status,'ACTIVE') AS status,
	               s.cancel_reason
	        FROM sales s
	        LEFT JOIN customers c ON c.id = s.customer_id
	        WHERE 1=1
	        """);
	    List<Object> params = new ArrayList<>();
	
	    // status filter
	    if (statusFilter == null || statusFilter.isBlank() || "ACTIVE".equalsIgnoreCase(statusFilter)) {
	        sb.append(" AND COALESCE(s.status,'ACTIVE') = 'ACTIVE' ");
	    } else if ("CANCELLED".equalsIgnoreCase(statusFilter)) {
	        sb.append(" AND COALESCE(s.status,'ACTIVE') = 'CANCELLED' ");
	    } else if ("ALL".equalsIgnoreCase(statusFilter)) {
	        // no-op: include all
	    } else {
	        // unknown value -> default to ACTIVE
	        sb.append(" AND COALESCE(s.status,'ACTIVE') = 'ACTIVE' ");
	    }
	
	    if (customerId != null) { sb.append(" AND s.customer_id = ?"); params.add(customerId); }
	    if (from != null)       { sb.append(" AND date(s.invoice_date) >= date(?)"); params.add(from.toString()); }
	    if (to != null)         { sb.append(" AND date(s.invoice_date) <= date(?)"); params.add(to.toString()); }
	    sb.append(" ORDER BY s.invoice_date DESC, s.id DESC");
	
	    List<SaleSummary> out = new ArrayList<>();
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(sb.toString())) {
	        for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                SaleSummary x = new SaleSummary();
	                x.setId(rs.getInt("id"));
	                x.setCustomerName(rs.getString("customer_name"));
	                x.setInvoiceNo(rs.getString("invoice_no"));
	                x.setInvoiceDate(LocalDate.parse(rs.getString("invoice_date")));
	                x.setTaxableAmount(rs.getDouble("taxable_amount"));
	                x.setCgstAmount(rs.getDouble("cgst_amount"));
	                x.setSgstAmount(rs.getDouble("sgst_amount"));
	                x.setIgstAmount(rs.getDouble("igst_amount"));
	                x.setUtgstAmount(rs.getDouble("utgst_amount"));
	                x.setGrandTotal(rs.getDouble("grand_total"));
	                x.setPaymentMode(rs.getString("payment_mode"));
	                x.setStatus(rs.getString("status"));
	                x.setCancelReason(rs.getString("cancel_reason")); // <-- set cancel reason
	                out.add(x);
	            }
	        }
	    } catch (SQLException e) {
	        throw new RuntimeException("Load sales failed", e);
	    }
	    return out;
	}
	
	public List<SaleSummary> findByFilters(Integer customerId, LocalDate from, LocalDate to) {
	    return findByFilters(customerId, from, to, "ACTIVE");
	}

    // --- NEW: load sale items for one sale ---
    public List<SaleItem> findItems(int saleId) {
        String sql = """
            SELECT id, sale_id, product_id, description, hsn_code, qty, unit_price, discount_amount, gst_rate,
                   taxable_value, cgst_rate, sgst_rate, igst_rate, utgst_rate,
                   cgst_amount, sgst_amount, igst_amount, utgst_amount, line_total
            FROM sale_items WHERE sale_id = ? ORDER BY id
            """;
        List<SaleItem> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    SaleItem it = new SaleItem();
                    it.setId(rs.getInt("id"));
                    it.setSaleId(rs.getInt("sale_id"));
                    it.setProductId((Integer) rs.getObject("product_id"));
                    it.setDescription(rs.getString("description"));
                    it.setHsnCode(rs.getString("hsn_code"));
                    it.setQty(rs.getDouble("qty"));
                    it.setUnitPrice(rs.getDouble("unit_price"));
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
            throw new RuntimeException("Load sale items failed", e);
        }
        return out;
    }

    public void updatePdfPath(Connection c, int saleId, String pdfPath) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE sales SET pdf_path=? WHERE id=?")) {
            if (pdfPath == null) ps.setNull(1, Types.VARCHAR); else ps.setString(1, pdfPath);
            ps.setInt(2, saleId);
            ps.executeUpdate();
        }
    }

    public void clearPdfPath(int saleId) {
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE sales SET pdf_path=NULL WHERE id=?")) {
            ps.setInt(1, saleId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Clear pdf_path failed", e);
        }
    }

    public String getPdfPath(int saleId) {
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT pdf_path FROM sales WHERE id=?")) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Fetch pdf_path failed", e);
        }
    }

    public double totalByDate(LocalDate date) {
        String sql = "SELECT SUM(grand_total) FROM sales WHERE invoice_date=? AND COALESCE(status,'ACTIVE')='ACTIVE'";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, date.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load sales total", e);
        }
    }

    public Sale findFullSale(int saleId) {
	    Sale s = new Sale();
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement("SELECT * FROM sales WHERE id=?")) {
	        ps.setInt(1, saleId);
	        try (ResultSet rs = ps.executeQuery()) {
	            if (rs.next()) {
	                s.setId(rs.getInt("id"));
	                s.setCustomerId((Integer) rs.getObject("customer_id"));
	                s.setInvoiceNo(rs.getString("invoice_no"));
	                s.setInvoiceDate(LocalDate.parse(rs.getString("invoice_date")));
	                String invTime = null;
	                try { invTime = rs.getString("invoice_time"); } catch (SQLException ignore) {}
	                if (invTime != null && !invTime.isBlank()) {
	                    try {
	                        s.setInvoiceTime(java.time.LocalDateTime.parse(invTime));
	                    } catch (Exception e) {
	                        // fallback: try parse as LocalDate then set at start of day
	                        try {
	                            s.setInvoiceTime(java.time.LocalDate.parse(invTime).atStartOfDay());
	                        } catch (Exception ignore) {}
	                    }
	                }
	                s.setBillingName(rs.getString("billing_name"));
	                s.setBillingAddress(rs.getString("billing_address"));
	                s.setBillingGstin(rs.getString("billing_gstin"));
	                s.setBillingPhone(rs.getString("billing_phone"));
	                s.setBillingStateCode(rs.getString("billing_state_code"));
	                s.setGstMode(rs.getString("gst_mode"));
	                s.setTaxableAmount(rs.getDouble("taxable_amount"));
	                s.setCgstAmount(rs.getDouble("cgst_amount"));
	                s.setSgstAmount(rs.getDouble("sgst_amount"));
	                s.setIgstAmount(rs.getDouble("igst_amount"));
	                s.setUtgstAmount(rs.getDouble("utgst_amount"));
	                s.setRoundOff(rs.getDouble("round_off"));
	                s.setGrandTotal(rs.getDouble("grand_total"));
	                s.setPaymentMode(rs.getString("payment_mode"));
	                s.setPaymentStatus(rs.getString("payment_status"));
	
	                // ship-to fields if present
	                s.setShiptoName(rs.getString("shipto_name"));
	                s.setShiptoAddress(rs.getString("shipto_address"));
	                try {
	                    String sp = rs.getString("shipto_phone");
	                    if (sp != null) s.setShiptoPhone(sp);
	                } catch (SQLException ignored) { /* column may not exist */ }
	                s.setShiptoStateCode(rs.getString("shipto_state_code"));
	
	                // --- NEW: populate cancellation/status fields ---
	                try {
	                    String status = rs.getString("status");
	                    if (status != null) s.setStatus(status);
	                } catch (SQLException ignored) { /* column may not exist prior to migration */ }
	
	                try {
	                    String reason = rs.getString("cancel_reason");
	                    if (reason != null) s.setCancelReason(reason);
	                } catch (SQLException ignored) { /* column may not exist */ }
	
	                try {
	                    String cancelledAtStr = rs.getString("cancelled_at");
	                    if (cancelledAtStr != null && !cancelledAtStr.isBlank()) {
	                        // cancelled_at may be "YYYY-MM-DD" or "YYYY-MM-DD HH:MM:SS"
	                        try {
	                            // try LocalDateTime first
	                            java.time.LocalDateTime dt = java.time.LocalDateTime.parse(cancelledAtStr);
	                            s.setCancelledAt(dt.toLocalDate()); // model currently stores LocalDate
	                        } catch (Exception ex1) {
	                            try {
	                                // try parsing date part only
	                                java.time.LocalDate d = java.time.LocalDate.parse(cancelledAtStr.substring(0, 10));
	                                s.setCancelledAt(d);
	                            } catch (Exception ex2) {
	                                // ignore parsing error; leave cancelledAt null
	                            }
	                        }
	                    }
	                } catch (SQLException ignored) {}
	                // --- end cancellation fields ---
	            }
	        }
	
	        // populate items
	        s.getItems().clear();
	        s.getItems().addAll(findItems(saleId));
	
	    } catch (SQLException e) {
	        throw new RuntimeException("Load full sale failed", e);
	    }
	    return s;
	}
}