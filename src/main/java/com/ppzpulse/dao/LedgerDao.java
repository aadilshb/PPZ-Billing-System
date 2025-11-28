package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.LedgerEntry;
import com.ppzpulse.model.PaymentVoucher;
import com.ppzpulse.model.ReceiptVoucher;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class LedgerDao {

    private final CounterDao counterDao = new CounterDao();

    // ----- Opening balances setters -----
    public void upsertCustomerOpening(int customerId, double amount, String type) {
        String sql = "INSERT INTO customers_opening(customer_id,amount,type) VALUES(?,?,?) " +
                "ON CONFLICT(customer_id) DO UPDATE SET amount=excluded.amount, type=excluded.type";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setDouble(2, Math.max(0, amount));
            ps.setString(3, type);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Save opening failed", e);
        }
    }

    public void upsertSupplierOpening(int supplierId, double amount, String type) {
        String sql = "INSERT INTO suppliers_opening(supplier_id,amount,type) VALUES(?,?,?) " +
                "ON CONFLICT(supplier_id) DO UPDATE SET amount=excluded.amount, type=excluded.type";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, supplierId);
            ps.setDouble(2, Math.max(0, amount));
            ps.setString(3, type);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Save opening failed", e);
        }
    }

    // ----- Add money movements -----
    // --- Add Receipt with voucher ---
    public ReceiptVoucher addReceipt(int customerId, LocalDate date, double amount, String mode, String notes) {
        try (Connection c = Database.getInstance().getConnection()) {
            int seq = counterDao.incrementAndGet(c, "receipt_voucher");

            // pull prefix from settings (fallback to RCPT)
            com.ppzpulse.dao.ShopSettingsDao sdao = new com.ppzpulse.dao.ShopSettingsDao();
            String prefix = sdao.get().getReceiptPrefix();
            if (prefix == null || prefix.isBlank()) prefix = "RCPT";
            String voucherNo = String.format("%s-%06d", prefix.trim(), seq);

            String sql = "INSERT INTO receipts(customer_id, receipt_date, receipt_time, amount, mode, notes, voucher_no) VALUES (?,?,?,?,?,?,?)";
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            	ps.setInt(1, customerId);
            	ps.setString(2, date.toString()); // receipt_date (date-only)
            	ps.setString(3, java.time.LocalDateTime.now().toString()); // receipt_time (ISO datetime)
            	ps.setDouble(4, amount);
            	ps.setString(5, mode);
            	ps.setString(6, notes);
            	ps.setString(7, voucherNo);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        ReceiptVoucher rv = new ReceiptVoucher();
                        rv.setId(rs.getInt(1));
                        rv.setVoucherNo(voucherNo);
                        rv.setDate(date);
                        rv.setAmount(amount);
                        rv.setMode(mode);
                        rv.setNotes(notes);
                        return rv;
                    }
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Add receipt failed", e);
        }
        return null;
    }

    // --- Add Payment with voucher ---
    public PaymentVoucher addPayment(int supplierId, LocalDate date, double amount, String mode, String notes) {
	    try (Connection c = Database.getInstance().getConnection()) {
	        int seq = counterDao.incrementAndGet(c, "payment_voucher");
	
	        com.ppzpulse.dao.ShopSettingsDao sdao = new com.ppzpulse.dao.ShopSettingsDao();
	        String prefix = sdao.get().getPaymentPrefix();
	        if (prefix == null || prefix.isBlank()) prefix = "PMT";
	        String voucherNo = String.format("%s-%06d", prefix.trim(), seq);
	
	        String sql = "INSERT INTO payments(supplier_id, payment_date, payment_time, amount, mode, notes, voucher_no) VALUES (?,?,?,?,?,?,?)";
	        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
	            ps.setInt(1, supplierId);
	            ps.setString(2, date.toString());
	            ps.setString(3, java.time.LocalDateTime.now().toString());
	            ps.setDouble(4, amount);
	            ps.setString(5, mode);
	            ps.setString(6, notes);
	            ps.setString(7, voucherNo);
	            ps.executeUpdate();
	
	            try (ResultSet rs = ps.getGeneratedKeys()) {
	                if (rs.next()) {
	                    PaymentVoucher pv = new PaymentVoucher();
	                    pv.setId(rs.getInt(1));
	                    pv.setVoucherNo(voucherNo);
	                    pv.setDate(date);
	                    pv.setAmount(amount);
	                    pv.setMode(mode);
	                    pv.setNotes(notes);
	
	                    // … keep your existing PDF generation/update block …
	                    return pv;
	                }
	            }
	        }
	    } catch (SQLException e) {
	        throw new RuntimeException("Add payment failed", e);
	    }
	    return null;
	}

    // ----- Delete money movements -----
    public void deleteReceipt(int receiptId) {
        String sql = "DELETE FROM receipts WHERE id=?";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, receiptId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Delete receipt failed", e);
        }
    }

    public void deletePayment(int paymentId) {
        String sql = "DELETE FROM payments WHERE id=?";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, paymentId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Delete payment failed", e);
        }
    }

    // ----- Customer ledger -----
    public List<LedgerEntry> customerLedger(int customerId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection()) {

            // Opening
            String opType = "DR";
            double opAmt = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT amount,type FROM customers_opening WHERE customer_id=?")) {
                ps.setInt(1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        opAmt = rs.getDouble(1);
                        opType = rs.getString(2);
                    }
                }
            }
            if (opAmt > 0) {
                LedgerEntry e = new LedgerEntry();
                e.setDate(from);
                e.setType("Opening " + opType);
                if ("DR".equals(opType)) e.setDebit(opAmt);
                else e.setCredit(opAmt);
                e.setRef("-");
                out.add(e);
            }

            // Sales
            String sSql = """
            		  SELECT invoice_date, invoice_no, grand_total FROM sales
            		  WHERE customer_id = ? AND coalesce(status,'ACTIVE')='ACTIVE'
            		    AND date(invoice_date) BETWEEN date(?) AND date(?)
            		  ORDER BY invoice_date, id
            		""";
            try (PreparedStatement ps = c.prepareStatement(sSql)) {
                ps.setInt(1, customerId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LedgerEntry e = new LedgerEntry();
                        e.setDate(LocalDate.parse(rs.getString(1)));
                        e.setType("Invoice");
                        e.setRef(rs.getString(2));
                        e.setDebit(rs.getDouble(3));
                        out.add(e);
                    }
                }
            }

            // Receipts
            String rSql = """
              SELECT id, receipt_date, amount, mode, COALESCE(notes,''), voucher_no, pdf_path FROM receipts
              WHERE customer_id = ? AND date(receipt_date) BETWEEN date(?) AND date(?)
              ORDER BY receipt_date, id
            """;
            try (PreparedStatement ps = c.prepareStatement(rSql)) {
                ps.setInt(1, customerId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LedgerEntry e = new LedgerEntry();
                        e.setId(rs.getInt(1)); // keep id for deletion
                        e.setDate(LocalDate.parse(rs.getString(2)));
                        e.setType("Receipt " + nz(rs.getString(4))); // Receipt + mode
                        e.setRef(nz(rs.getString(6)));               // voucher_no
                        e.setExtra(rs.getString(7));                 // pdf_path
                        e.setCredit(rs.getDouble(3));
                        out.add(e);
                    }
                }
            }

            out.sort((a, b) -> {
                int d = a.getDate().compareTo(b.getDate());
                return d != 0 ? d : a.getType().compareTo(b.getType());
            });

            double bal = 0;
            for (LedgerEntry e : out) {
                bal += e.getDebit() - e.getCredit();
                e.setRunning(round2(bal));
            }
            return out;

        } catch (SQLException e) {
            throw new RuntimeException("Load customer ledger failed", e);
        }
    }

    // ----- Supplier ledger -----
    public List<LedgerEntry> supplierLedger(int supplierId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection()) {

            String opType = "CR";
            double opAmt = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT amount,type FROM suppliers_opening WHERE supplier_id=?")) {
                ps.setInt(1, supplierId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        opAmt = rs.getDouble(1);
                        opType = rs.getString(2);
                    }
                }
            }
            if (opAmt > 0) {
                LedgerEntry e = new LedgerEntry();
                e.setDate(from);
                e.setType("Opening " + opType);
                if ("CR".equals(opType)) e.setCredit(opAmt);
                else e.setDebit(opAmt);
                e.setRef("-");
                out.add(e);
            }

            // Purchases
            String pSql = """
            		  SELECT invoice_date, invoice_no, grand_total FROM purchases
            		  WHERE supplier_id = ? AND coalesce(status,'ACTIVE')='ACTIVE'
            		    AND date(invoice_date) BETWEEN date(?) AND date(?)
            		  ORDER BY invoice_date, id
            		""";
            try (PreparedStatement ps = c.prepareStatement(pSql)) {
                ps.setInt(1, supplierId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LedgerEntry e = new LedgerEntry();
                        e.setDate(LocalDate.parse(rs.getString(1)));
                        e.setType("Purchase");
                        e.setRef(rs.getString(2));
                        e.setCredit(rs.getDouble(3));
                        out.add(e);
                    }
                }
            }

            // Payments
            String paySql = """
              SELECT id, payment_date, amount, mode, COALESCE(notes,''), voucher_no, pdf_path FROM payments
              WHERE supplier_id = ? AND date(payment_date) BETWEEN date(?) AND date(?)
              ORDER BY payment_date, id
            """;
            try (PreparedStatement ps = c.prepareStatement(paySql)) {
                ps.setInt(1, supplierId);
                ps.setString(2, from.toString());
                ps.setString(3, to.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LedgerEntry e = new LedgerEntry();
                        e.setId(rs.getInt(1)); // keep id for deletion
                        e.setDate(LocalDate.parse(rs.getString(2)));
                        e.setType("Payment " + nz(rs.getString(4))); // Payment + mode
                        e.setRef(nz(rs.getString(6)));               // voucher_no
                        e.setExtra(rs.getString(7));                 // pdf_path
                        e.setDebit(rs.getDouble(3));
                        out.add(e);
                    }
                }
            }

            out.sort((a, b) -> {
                int d = a.getDate().compareTo(b.getDate());
                return d != 0 ? d : a.getType().compareTo(b.getType());
            });

            double bal = 0;
            for (LedgerEntry e : out) {
                bal += e.getCredit() - e.getDebit();
                e.setRunning(round2(bal));
            }
            return out;

        } catch (SQLException e) {
            throw new RuntimeException("Load supplier ledger failed", e);
        }
    }

    // ----- Outstanding -----
    public double customerOutstanding(int customerId, LocalDate upTo) {
        try (Connection c = Database.getInstance().getConnection()) {
            double op = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT amount,type FROM customers_opening WHERE customer_id=?")) {
                ps.setInt(1, customerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next())
                        op = "DR".equals(rs.getString(2)) ? rs.getDouble(1) : -rs.getDouble(1);
                }
            }
            double sales = sum(c,
            	    "SELECT COALESCE(SUM(grand_total),0) FROM sales WHERE customer_id=? AND coalesce(status,'ACTIVE')='ACTIVE' AND date(invoice_date)<=date(?)",
            	    customerId, upTo.toString());
            double receipts = sum(c, "SELECT COALESCE(SUM(amount),0) FROM receipts WHERE customer_id=? AND date(receipt_date)<=date(?)", customerId, upTo.toString());
            return round2(op + sales - receipts);
        } catch (SQLException e) {
            throw new RuntimeException("Customer outstanding failed", e);
        }
    }

    public double supplierOutstanding(int supplierId, LocalDate upTo) {
        try (Connection c = Database.getInstance().getConnection()) {
            double op = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT amount,type FROM suppliers_opening WHERE supplier_id=?")) {
                ps.setInt(1, supplierId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next())
                        op = "CR".equals(rs.getString(2)) ? rs.getDouble(1) : -rs.getDouble(1);
                }
            }
            double purchases = sum(c,
            	    "SELECT COALESCE(SUM(grand_total),0) FROM purchases WHERE supplier_id=? AND coalesce(status,'ACTIVE')='ACTIVE' AND date(invoice_date)<=date(?)",
            	    supplierId, upTo.toString());
            double payments = sum(c, "SELECT COALESCE(SUM(amount),0) FROM payments WHERE supplier_id=? AND date(payment_date)<=date(?)", supplierId, upTo.toString());
            return round2(op + purchases - payments);
        } catch (SQLException e) {
            throw new RuntimeException("Supplier outstanding failed", e);
        }
    }

    // --- helpers ---
    private static double sum(Connection c, String sql, int id, String date) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.setString(2, date);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0;
            }
        }
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

 // Auto-post from Sale
    public void addReceiptAuto(int customerId, LocalDate date, double amount, String mode, String invoiceNo) {
        String sql = "INSERT INTO receipts(customer_id, receipt_date, amount, mode, notes, voucher_no) VALUES (?,?,?,?,?,?)";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            ps.setString(2, date.toString());
            ps.setDouble(3, amount);
            ps.setString(4, mode == null ? "Auto" : mode);
            ps.setString(5, "Auto from Sale " + invoiceNo);
            ps.setString(6, invoiceNo); // save invoiceNo as voucher_no
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Auto receipt insert failed", e);
        }
    }

 // Auto-post from Purchase
    public void addPaymentAuto(int supplierId, LocalDate date, double amount, String invoiceNo) {
        String sql = "INSERT INTO payments(supplier_id, payment_date, amount, mode, notes, voucher_no) VALUES (?,?,?,?,?,?)";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, supplierId);
            ps.setString(2, date.toString());
            ps.setDouble(3, amount);
            ps.setString(4, "Auto");
            ps.setString(5, "Auto from Purchase " + invoiceNo);
            ps.setString(6, invoiceNo); // save invoiceNo as voucher_no
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Auto payment insert failed", e);
        }
    }
    
 // ----------------- New: Invoice & MoneyFlow extractors for Statements -----------------

    /**
     * Invoice list for customer between dates. Each entry: Date, Type=Invoice, Ref=invoice_no, Debit=grand_total.
     */
    public List<LedgerEntry> customerInvoices(int customerId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        String sSql = """
              SELECT invoice_date, invoice_no, grand_total
              FROM sales
              WHERE customer_id = ? AND coalesce(status,'ACTIVE')='ACTIVE'
                AND date(invoice_date) BETWEEN date(?) AND date(?)
              ORDER BY invoice_date, id
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sSql)) {
            ps.setInt(1, customerId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LedgerEntry e = new LedgerEntry();
                    e.setDate(LocalDate.parse(rs.getString(1)));
                    e.setType("Invoice");
                    e.setRef(rs.getString(2));
                    e.setDebit(rs.getDouble(3)); // invoice increases receivable
                    out.add(e);
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Load customer invoices failed", ex);
        }
        return out;
    }

    /**
     * Money-flow list (receipts) for customer between dates. Each entry: Date, Type=Receipt, Ref=voucher or details, Debit=amount.
     */
    public List<LedgerEntry> customerMoneyFlow(int customerId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        String rSql = """
          SELECT id, receipt_date, amount, mode, COALESCE(notes,''), COALESCE(voucher_no,'') voucher_no, COALESCE(pdf_path,'') pdf_path
          FROM receipts
          WHERE customer_id = ? AND date(receipt_date) BETWEEN date(?) AND date(?)
          ORDER BY receipt_date, id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(rSql)) {
            ps.setInt(1, customerId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LedgerEntry e = new LedgerEntry();
                    e.setId(rs.getInt(1));
                    e.setDate(LocalDate.parse(rs.getString(2)));
                    e.setType("Receipt");
                    String voucher = nz(rs.getString(6));
                    double amt = rs.getDouble(3);
                    String mode = nz(rs.getString(4));
                    String notes = nz(rs.getString(5));
                    String ref = voucher.isBlank()
                            ? (String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes))
                            : voucher + (mode.isBlank() && notes.isBlank() ? "" : " - " + (mode.isBlank() ? notes : mode + (notes.isBlank() ? "" : " / " + notes)));
                    e.setRef(ref);
                    e.setExtra(nz(rs.getString(7))); // pdf_path
                    e.setDebit(amt); // money received
                    out.add(e);
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Load customer receipts failed", ex);
        }
        return out;
    }

    /**
     * Invoice list for supplier between dates. Each entry: Date, Type=Purchase, Ref=invoice_no, Credit=grand_total.
     */
    public List<LedgerEntry> supplierInvoices(int supplierId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        String pSql = """
              SELECT invoice_date, invoice_no, grand_total
              FROM purchases
              WHERE supplier_id = ? AND coalesce(status,'ACTIVE')='ACTIVE'
                AND date(invoice_date) BETWEEN date(?) AND date(?)
              ORDER BY invoice_date, id
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(pSql)) {
            ps.setInt(1, supplierId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LedgerEntry e = new LedgerEntry();
                    e.setDate(LocalDate.parse(rs.getString(1)));
                    e.setType("Purchase");
                    e.setRef(rs.getString(2));
                    e.setCredit(rs.getDouble(3)); // purchase increases payable
                    out.add(e);
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Load supplier invoices failed", ex);
        }
        return out;
    }

    /**
     * Money-flow list (payments) for supplier between dates. Each entry: Date, Type=Payment, Ref=voucher or details, Credit=amount.
     */
    public List<LedgerEntry> supplierMoneyFlow(int supplierId, LocalDate from, LocalDate to) {
        List<LedgerEntry> out = new ArrayList<>();
        String pSql = """
          SELECT id, payment_date, amount, mode, COALESCE(notes,''), COALESCE(voucher_no,''), COALESCE(pdf_path,'')
          FROM payments
          WHERE supplier_id = ? AND date(payment_date) BETWEEN date(?) AND date(?)
          ORDER BY payment_date, id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(pSql)) {
            ps.setInt(1, supplierId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LedgerEntry e = new LedgerEntry();
                    e.setId(rs.getInt(1));
                    e.setDate(LocalDate.parse(rs.getString(2)));
                    e.setType("Payment");
                    String voucher = nz(rs.getString(6));
                    double amt = rs.getDouble(3);
                    String mode = nz(rs.getString(4));
                    String notes = nz(rs.getString(5));
                    String ref = voucher.isBlank()
                            ? (String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes))
                            : voucher + (mode.isBlank() && notes.isBlank() ? "" : " - " + (mode.isBlank() ? notes : mode + (notes.isBlank() ? "" : " / " + notes)));
                    e.setRef(ref);
                    e.setExtra(nz(rs.getString(7))); // pdf_path
                    e.setCredit(amt); // money sent (reduces payable)
                    out.add(e);
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Load supplier payments failed", ex);
        }
        return out;
    }
}