package com.ppzpulse.service;

import com.ppzpulse.dao.CounterDao;
import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.dao.SaleDao;
import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.dao.LedgerDao;
import com.ppzpulse.db.Database;
import com.ppzpulse.model.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;

public class SalesService {

    private final SaleDao saleDao = new SaleDao();
    private final ProductDao productDao = new ProductDao();
    private final ShopSettingsDao settingsDao = new ShopSettingsDao();
    private final CounterDao counterDao = new CounterDao();
    private final PdfService pdfService = new PdfService();
    @SuppressWarnings("unused")
    private final LedgerDao ledgerDao = new LedgerDao();

    public static final Set<String> UT_NO_LEGISLATURE = Set.of("04","26","31","35","38");

    public String saveSale(Sale s) {
        if (s.getItems().isEmpty()) throw new IllegalArgumentException("Add at least one item.");

        String prefix = "INV";
        String shopState = "27";
        ShopSettings shop = settingsDao.get();
        if (shop.getStateCode() != null) shopState = shop.getStateCode().trim();

        try (Connection c = Database.getInstance().getConnection()) {
            c.setAutoCommit(false);
            try {
                int seq = counterDao.incrementAndGet(c, "sales_invoice");
                // read prefix from settings_shop
                try (PreparedStatement ps = c.prepareStatement("SELECT invoice_prefix FROM settings_shop WHERE id=1");
                     ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String p = rs.getString(1);
                        if (p != null && !p.isBlank()) prefix = p.trim();
                    }
                }
                s.setInvoiceNo(String.format("%s-%06d", prefix, seq));

                s.setInvoiceTime(java.time.LocalDateTime.now());
                
                // determine GST mode
                String custState = (s.getBillingStateCode() == null) ? "" : s.getBillingStateCode().trim();
                String mode = shopState.equals(custState)
                        ? (UT_NO_LEGISLATURE.contains(shopState) ? "INTRA_UTGST" : "INTRA_SGST")
                        : "INTER_IGST";
                s.setGstMode(mode);

                // compute lines + check stock
                double taxableSum = 0, cgst = 0, sgst = 0, igst = 0, utgst = 0;
                for (SaleItem it : s.getItems()) {
                    if (it.getQty() <= 0) throw new IllegalArgumentException("Qty must be > 0");
                    // stock check
                    double available = currentStock(c, it.getProductId());
                    if (available < it.getQty()) {
                        throw new IllegalArgumentException("Insufficient stock for " + it.getDescription()
                                + " (have " + available + ", need " + it.getQty() + ")");
                    }

                    double taxable = Math.max(0, it.getQty() * it.getUnitPrice() - it.getDiscountAmount());
                    it.setTaxableValue(round2(taxable));
                    switch (mode) {
                        case "INTER_IGST" -> {
                            it.setIgstRate(it.getGstRate());
                            it.setIgstAmount(round2(taxable * it.getGstRate() / 100.0));
                        }
                        case "INTRA_SGST" -> {
                            double half = it.getGstRate() / 2.0;
                            it.setCgstRate(half);
                            it.setSgstRate(half);
                            it.setCgstAmount(round2(taxable * half / 100.0));
                            it.setSgstAmount(round2(taxable * half / 100.0));
                        }
                        case "INTRA_UTGST" -> {
                            double half = it.getGstRate() / 2.0;
                            it.setCgstRate(half);
                            it.setUtgstRate(half);
                            it.setCgstAmount(round2(taxable * half / 100.0));
                            it.setUtgstAmount(round2(taxable * half / 100.0));
                        }
                    }
                    double lineTax = it.getCgstAmount() + it.getSgstAmount() + it.getIgstAmount() + it.getUtgstAmount();
                    it.setLineTotal(round2(taxable + lineTax));

                    taxableSum += it.getTaxableValue();
                    cgst += it.getCgstAmount();
                    sgst += it.getSgstAmount();
                    igst += it.getIgstAmount();
                    utgst += it.getUtgstAmount();
                }

                double exact = taxableSum + cgst + sgst + igst + utgst;
                double rounded = applyRounding(exact, shop.getRoundingMode());

                s.setTaxableAmount(round2(taxableSum));
                s.setCgstAmount(round2(cgst));
                s.setSgstAmount(round2(sgst));
                s.setIgstAmount(round2(igst));
                s.setUtgstAmount(round2(utgst));
                s.setGrandTotal(rounded);
                s.setRoundOff(round2(rounded - exact));

                // persist header
                saleDao.insertHeader(c, s);
                // persist items + reduce stock
                for (SaleItem it : s.getItems()) {
                    it.setSaleId(s.getId());
                    saleDao.insertItem(c, s.getId(), it);
                    productDao.reduceStock(c, it.getProductId(), it.getQty());
                }

                // Generate PDF and save path before commit
                String pdfPath = pdfService.generateInvoice(s);
                saleDao.updatePdfPath(c, s.getId(), pdfPath);

                c.commit();

                // Auto-post to Ledger if paid
                if ("PAID".equalsIgnoreCase(s.getPaymentStatus()) && s.getCustomerId() != null) {
                    new LedgerDao().addReceiptAuto(
                            s.getCustomerId(),
                            s.getInvoiceDate(),
                            s.getGrandTotal(),
                            s.getPaymentMode(),
                            s.getInvoiceNo()
                    );
                }

                return pdfPath;

            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw new RuntimeException("Save sale failed: " + ex.getMessage(), ex);
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Save sale failed", e);
        }
    }

    /**
     * Cancel a sale (soft-delete):
     * - Restore stock for product lines
     * - Delete auto-generated ledger receipt (voucher_no = invoice_no)
     * - Mark sales row as CANCELLED with reason and timestamp
     * - Keep invoice PDF on disk (by default) but remove DB link if you prefer
     *
     * This is transactional.
     */
	public void cancelSale(int saleId, String reason) {
	    String invoiceNo = null;
	    String pdfPath = null;
	
	    try (Connection c = Database.getInstance().getConnection()) {
	        c.setAutoCommit(false);
	        try {
	            // Load header (invoice, pdf path, status)
	            try (PreparedStatement ps = c.prepareStatement(
	                    "SELECT invoice_no, pdf_path, coalesce(status,'ACTIVE') FROM sales WHERE id=?")) {
	                ps.setInt(1, saleId);
	                try (ResultSet rs = ps.executeQuery()) {
	                    if (!rs.next()) throw new IllegalArgumentException("Sale not found: id=" + saleId);
	                    invoiceNo = rs.getString(1);
	                    pdfPath = rs.getString(2);
	                    String status = rs.getString(3);
	                    if ("CANCELLED".equalsIgnoreCase(status)) {
	                        throw new IllegalStateException("Sale already cancelled: " + invoiceNo);
	                    }
	                }
	            }
	
	            // Restore stock for all product lines
	            try (PreparedStatement ps = c.prepareStatement(
	                    "SELECT product_id, qty FROM sale_items WHERE sale_id=? AND product_id IS NOT NULL")) {
	                ps.setInt(1, saleId);
	                try (ResultSet rs = ps.executeQuery()) {
	                    while (rs.next()) {
	                        int pid = rs.getInt(1);
	                        double qty = rs.getDouble(2);
	                        productDao.addStock(c, pid, qty);
	                    }
	                }
	            }
	
	            // Delete auto ledger receipts tied to this invoice (auto-post only)
	            if (invoiceNo != null) {
	                try (PreparedStatement ps = c.prepareStatement(
	                        "DELETE FROM receipts WHERE voucher_no=? AND notes LIKE 'Auto from Sale %'")) {
	                    ps.setString(1, invoiceNo);
	                    ps.executeUpdate();
	                }
	            }
	
	            // Mark header as cancelled with reason and timestamp
	            try (PreparedStatement ps = c.prepareStatement(
	                    "UPDATE sales SET status='CANCELLED', cancel_reason=?, cancelled_at=datetime('now') WHERE id=?")) {
	                ps.setString(1, reason == null ? "" : reason.trim());
	                ps.setInt(2, saleId);
	                ps.executeUpdate();
	            }
	
	         // If there's a PDF on disk, delete it and clear pdf_path in DB (audit copy will be recreated on reprint)
	            if (pdfPath != null && !pdfPath.isBlank()) {
	                try {
	                    File f = new File(pdfPath);
	                    if (f.exists() && f.isFile()) {
	                        try {
	                            if (!f.delete()) {
	                                // best-effort: if delete fails, try rename to .deleted (non-fatal)
	                                File fallback = new File(f.getParentFile(), f.getName() + ".deleted");
	                                try { f.renameTo(fallback); } catch (Exception ignore) {}
	                            }
	                        } catch (Exception ignore) {
	                            // ignore IO problems so cancellation still succeeds
	                        }
	                    }

	                    // Clear pdf_path in the same transaction
	                    try (PreparedStatement ps = c.prepareStatement("UPDATE sales SET pdf_path=NULL WHERE id=?")) {
	                        ps.setInt(1, saleId);
	                        ps.executeUpdate();
	                    }
	                } catch (Exception ex) {
	                    // don't fail cancellation because of file I/O — just continue
	                    System.err.println("Warning: failed to delete invoice PDF for cancelled sale: " + ex.getMessage());
	                }
	            }
	
	            c.commit();
	
	        } catch (Exception ex) {
	            c.rollback();
	            throw new RuntimeException("Cancel sale failed: " + ex.getMessage(), ex);
	        } finally {
	            c.setAutoCommit(true);
	        }
	    } catch (SQLException e) {
	        throw new RuntimeException("Cancel sale failed", e);
	    }
	}

    private double currentStock(Connection c, Integer productId) throws SQLException {
        if (productId == null) return 0;
        try (PreparedStatement ps = c.prepareStatement("SELECT stock_qty FROM products WHERE id=?")) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble(1);
                return 0;
            }
        }
    }

    private static double applyRounding(double value, String mode) {
        if (mode == null) mode = "NEAREST";
        switch (mode.toUpperCase()) {
            case "UP":     return Math.ceil(value);
            case "DOWN":   return Math.floor(value);
            case "NEAREST":
            default:       return Math.round(value);
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}