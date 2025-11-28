package com.ppzpulse.service;

import com.ppzpulse.dao.PurchaseDao;
import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.dao.LedgerDao;
import com.ppzpulse.db.Database;
import com.ppzpulse.model.*;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;

public class PurchaseService {

    private final PurchaseDao purchaseDao = new PurchaseDao();
    private final ProductDao productDao = new ProductDao();
    private final ShopSettingsDao settingsDao = new ShopSettingsDao();

    // UTs without legislature: Chandigarh(04), DNH & DD(26), Lakshadweep(31), A&N(35), Ladakh(38)
    private static final Set<String> UT_NO_LEGISLATURE = Set.of("04","26","31","35","38");

    public void savePurchase(Purchase p) {
        // compute taxes & totals first
        ShopSettings s = settingsDao.get();
        String shopState = nz2(s.getStateCode());
        String suppState = nz2(p.getSupplierStateCode());
        String mode;
        if (shopState.equals(suppState)) {
            mode = UT_NO_LEGISLATURE.contains(shopState) ? "INTRA_UTGST" : "INTRA_SGST";
        } else {
            mode = "INTER_IGST";
        }
        p.setGstMode(mode);

        double taxableSum = 0, cgst = 0, sgst = 0, igst = 0, utgst = 0;
        for (PurchaseItem it : p.getItems()) {
            double taxable = Math.max(0, it.getQty() * it.getUnitCost() - it.getDiscountAmount());
            it.setTaxableValue(round2(taxable));

            switch (mode) {
                case "INTER_IGST" -> {
                    it.setIgstRate(it.getGstRate());
                    double amt = taxable * it.getGstRate() / 100.0;
                    it.setIgstAmount(round2(amt));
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
        double rounded = applyRounding(exact, s.getRoundingMode());

        p.setTaxableAmount(round2(taxableSum));
        p.setCgstAmount(round2(cgst));
        p.setSgstAmount(round2(sgst));
        p.setIgstAmount(round2(igst));
        p.setUtgstAmount(round2(utgst));
        p.setGrandTotal(rounded);
        p.setRoundOff(round2(rounded - exact));

        // transaction: insert header+items and bump stock
        try (Connection c = Database.getInstance().getConnection()) {
            c.setAutoCommit(false);
            try {
                purchaseDao.insertHeader(c, p);
                for (PurchaseItem it : p.getItems()) {
                    it.setPurchaseId(p.getId());
                    purchaseDao.insertItem(c, p.getId(), it);

                    // 1) Update product cost using OLD stock (before adding new qty)
                    productDao.updateWeightedAvgCost(c, it.getProductId(), it.getQty(), it.getUnitCost());

                    // 2) Now increment the stock
                    productDao.addStock(c, it.getProductId(), it.getQty());
                }

                c.commit();

                // Auto-post to Ledger if paid
                if ("PAID".equalsIgnoreCase(p.getPaymentStatus()) && p.getSupplierId() != null) {
                    new LedgerDao().addPaymentAuto(
                            p.getSupplierId(),
                            p.getInvoiceDate(),
                            p.getGrandTotal(),
                            p.getInvoiceNo()
                    );
                }

            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Save purchase failed", e);
        }
    }

    /**
	 * Cancel a purchase (soft-delete):
	 * - Reverse stock additions for lines
	 * - Delete auto-generated ledger payment (voucher_no = invoice_no)
	 * - Mark purchases row as CANCELLED with reason and timestamp
	 */
	public void cancelPurchase(int purchaseId, String reason) {
	    String invoiceNo = null;
	
	    try (Connection c = Database.getInstance().getConnection()) {
	        c.setAutoCommit(false);
	        try {
	            // Load header and current status
	            try (PreparedStatement ps = c.prepareStatement(
	                    "SELECT invoice_no, coalesce(status,'ACTIVE') FROM purchases WHERE id=?")) {
	                ps.setInt(1, purchaseId);
	                try (ResultSet rs = ps.executeQuery()) {
	                    if (!rs.next()) throw new IllegalArgumentException("Purchase not found: id=" + purchaseId);
	                    invoiceNo = rs.getString(1);
	                    String status = rs.getString(2);
	                    if ("CANCELLED".equalsIgnoreCase(status)) {
	                        throw new IllegalStateException("Purchase already cancelled: " + invoiceNo);
	                    }
	                }
	            }
	
	         // Reverse stock (subtract previously added qty) — check current stock first
	            try (PreparedStatement ps = c.prepareStatement(
	                    "SELECT product_id, qty FROM purchase_items WHERE purchase_id=?")) {
	                ps.setInt(1, purchaseId);
	                try (ResultSet rs = ps.executeQuery()) {
	                    while (rs.next()) {
	                        int pid = rs.getInt(1);
	                        double qty = rs.getDouble(2);

	                        // load current stock for the product (snapshot read inside same transaction)
	                        double currentStock = 0.0;
	                        try (PreparedStatement ps2 = c.prepareStatement("SELECT stock_qty FROM products WHERE id=?")) {
	                            ps2.setInt(1, pid);
	                            try (ResultSet rs2 = ps2.executeQuery()) {
	                                if (rs2.next()) {
	                                    currentStock = rs2.getDouble(1);
	                                } else {
	                                    throw new IllegalStateException(
	                                            "Product not found when cancelling purchase. product_id=" + pid);
	                                }
	                            }
	                        }

	                        // If reversing the purchase would make stock negative, abort and explain to user.
	                        if (currentStock < qty - 1e-9) { // tiny epsilon to handle floating rounding
	                            throw new IllegalStateException(String.format(
	                                    "Cannot cancel purchase: product id %d has current stock %.2f which is less than the qty %.2f that would be removed.",
	                                    pid, currentStock, qty));
	                        }

	                        // OK — reduce stock
	                        productDao.reduceStock(c, pid, qty);
	                    }
	                }
	            }
	
	            // Delete auto ledger payments tied to this invoice (auto-post only)
	            if (invoiceNo != null) {
	                try (PreparedStatement ps = c.prepareStatement(
	                        "DELETE FROM payments WHERE voucher_no=? AND notes LIKE 'Auto from Purchase %'")) {
	                    ps.setString(1, invoiceNo);
	                    ps.executeUpdate();
	                }
	            }
	
	            // Mark header as cancelled
	            try (PreparedStatement ps = c.prepareStatement(
	                    "UPDATE purchases SET status='CANCELLED', cancel_reason=?, cancelled_at=datetime('now') WHERE id=?")) {
	                ps.setString(1, reason == null ? "" : reason.trim());
	                ps.setInt(2, purchaseId);
	                ps.executeUpdate();
	            }
	
	            c.commit();
	        } catch (Exception ex) {
	            c.rollback();
	            throw new RuntimeException("Cancel purchase failed: " + ex.getMessage(), ex);
	        } finally {
	            c.setAutoCommit(true);
	        }
	    } catch (SQLException e) {
	        throw new RuntimeException("Cancel purchase failed", e);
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

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static String nz2(String s) { return s == null ? "" : s.trim(); }
}