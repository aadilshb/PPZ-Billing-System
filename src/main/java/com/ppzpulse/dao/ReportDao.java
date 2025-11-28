package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.DailyTxn;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ReportDao {

    // ---- Helpers ----
    private static String groupExpr(String group) {
        // DAY -> YYYY-MM-DD, MONTH -> YYYY-MM
        return "MONTH".equalsIgnoreCase(group)
                ? "strftime('%Y-%m', %s)"   // month key
                : "date(%s)";               // day key
    }

    // ---------- Sales summaries ----------
    public List<Object[]> salesTotals(String group, String from, String to) {
        String keyExpr = String.format(groupExpr(group), "invoice_date"); // builds: date(invoice_date) OR strftime('%Y-%m', invoice_date)

        String sql = """
            SELECT %s AS g,
                   SUM(taxable_amount) AS taxable,
                   SUM(cgst_amount)    AS cgst,
                   SUM(sgst_amount+utgst_amount) AS sgstut,
                   SUM(igst_amount)    AS igst,
                   SUM(grand_total)    AS grand
            FROM sales
            WHERE coalesce(status,'ACTIVE')='ACTIVE'
              AND date(invoice_date) >= date(?) AND date(invoice_date) <= date(?)
            GROUP BY g
            ORDER BY g DESC
            """.formatted(keyExpr);

        return rows(sql, from, to);
    }

    public List<Object[]> salesByCustomer(String from, String to) {
        String sql = """
            SELECT COALESCE(c.name,'Cash Customer') AS customer,
                   SUM(s.taxable_amount) AS taxable,
                   SUM(s.cgst_amount)    AS cgst,
                   SUM(s.sgst_amount+s.utgst_amount) AS sgstut,
                   SUM(s.igst_amount)    AS igst,
                   SUM(s.grand_total)    AS grand
            FROM sales s
            LEFT JOIN customers c ON c.id = s.customer_id
            WHERE coalesce(s.status,'ACTIVE')='ACTIVE'
              AND date(s.invoice_date) >= date(?) AND date(s.invoice_date) <= date(?)
            GROUP BY customer
            ORDER BY customer
        """;
        return rows(sql, from, to);
    }

    // ---------- Purchase summaries ----------
    public List<Object[]> purchaseTotals(String group, String from, String to) {
        String keyExpr = String.format(groupExpr(group), "invoice_date");

        String sql = """
            SELECT %s AS g,
                   SUM(taxable_amount) AS taxable,
                   SUM(cgst_amount)    AS cgst,
                   SUM(sgst_amount+utgst_amount) AS sgstut,
                   SUM(igst_amount)    AS igst,
                   SUM(grand_total)    AS grand
            FROM purchases
            WHERE coalesce(status,'ACTIVE')='ACTIVE'
              AND date(invoice_date) >= date(?) AND date(invoice_date) <= date(?)
            GROUP BY g
            ORDER BY g DESC
            """.formatted(keyExpr);

        return rows(sql, from, to);
    }

    public List<Object[]> purchaseBySupplier(String from, String to) {
        String sql = """
            SELECT s.name AS supplier,
                   SUM(p.taxable_amount) AS taxable,
                   SUM(p.cgst_amount)    AS cgst,
                   SUM(p.sgst_amount+p.utgst_amount) AS sgstut,
                   SUM(p.igst_amount)    AS igst,
                   SUM(p.grand_total)    AS grand
            FROM purchases p
            JOIN suppliers s ON s.id = p.supplier_id
            WHERE coalesce(p.status,'ACTIVE')='ACTIVE'
              AND date(p.invoice_date) >= date(?) AND date(p.invoice_date) <= date(?)
            GROUP BY supplier
            ORDER BY supplier
        """;
        return rows(sql, from, to);
    }

    // ---------- Common fetch ----------
    private List<Object[]> rows(String sql, String from, String to) {
        List<Object[]> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, from);
            ps.setString(2, to);
            try (ResultSet rs = ps.executeQuery()) {
                int cols = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    Object[] arr = new Object[cols];
                    for (int i=1;i<=cols;i++) arr[i-1] = rs.getObject(i);
                    out.add(arr);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Report query failed", e);
        }
        return out;
    }
    
    public List<DailyTxn> dailyTransactions(LocalDate day) {
	    String d = day.toString();
	    List<DailyTxn> out = new ArrayList<>();
	
	    // We'll collect simple keys for matching auto-generated receipts/payments:
	    // key format: TYPE|party|amount  (TYPE = SALE or PURCHASE)
	    List<String> saleKeys = new ArrayList<>();
	    List<String> purchKeys = new ArrayList<>();
	
	 // Sales (money in from customers) - only count as money-in when payment_status = 'PAID'
	    String qs = """
	        SELECT s.invoice_date,
	               COALESCE(c.name,'Cash Customer') party,
	               s.invoice_no,
	               s.grand_total,
	               COALESCE(s.payment_status,'') payment_status,
	               COALESCE(s.payment_mode,'') payment_mode
	        FROM sales s LEFT JOIN customers c ON c.id=s.customer_id
	        WHERE coalesce(s.status,'ACTIVE')='ACTIVE' AND date(s.invoice_date)=date(?) ORDER BY s.id
	    """;
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(qs)) {
	        ps.setString(1, d);
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                DailyTxn t = new DailyTxn();
	                t.setDate(LocalDate.parse(rs.getString(1)));
	                t.setType("SALE");
	                t.setParty(rs.getString(2));
	                t.setRef(rs.getString(3));
	                t.setAmount(rs.getDouble(4));
	                String payStatus = rs.getString(5);
	                String payMode = rs.getString(6);
	                // Only treat sale as money-in if marked PAID
	                if ("PAID".equalsIgnoreCase(payStatus)) {
	                    t.setDebit(t.getAmount());
	                } else {
	                    // leave debit = 0 for credit sales
	                }
	                out.add(t);

	                // record key for matching auto receipts (use amount formatted to 2 decimals)
	                saleKeys.add(("SALE|" + (rs.getString(2) == null ? "Cash Customer" : rs.getString(2)).trim()
	                              + "|" + String.format("%.2f", rs.getDouble(4))));
	            }
	        }
	    } catch (SQLException e) { throw new RuntimeException(e); }
	
	 // Purchases (money out to suppliers) - only count as money-out when payment_status = 'PAID'
	    String qp = """
	        SELECT p.invoice_date,
	               s.name party,
	               p.invoice_no,
	               p.grand_total,
	               COALESCE(p.payment_status,'') payment_status
	        FROM purchases p JOIN suppliers s ON s.id=p.supplier_id
	        WHERE coalesce(p.status,'ACTIVE')='ACTIVE' AND date(p.invoice_date)=date(?) ORDER BY p.id
	    """;
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(qp)) {
	        ps.setString(1, d);
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                DailyTxn t = new DailyTxn();
	                t.setDate(LocalDate.parse(rs.getString(1)));
	                t.setType("PURCHASE");
	                t.setParty(rs.getString(2));
	                t.setRef(rs.getString(3));
	                t.setAmount(rs.getDouble(4));
	                String payStatus = rs.getString(5);
	                // Only treat purchase as money-out if marked PAID
	                if ("PAID".equalsIgnoreCase(payStatus)) {
	                    t.setCredit(t.getAmount());
	                }
	                out.add(t);

	                purchKeys.add(("PURCHASE|" + (rs.getString(2) == null ? "" : rs.getString(2)).trim()
	                               + "|" + String.format("%.2f", rs.getDouble(4))));
	            }
	        }
	    } catch (SQLException e) { throw new RuntimeException(e); }
	
	    // Receipts (money in) - skip those that appear to be auto-generated for sales
	    String qr = """
	        SELECT r.receipt_date, COALESCE(c.name,'Cash Customer') party, COALESCE(r.notes,''), r.amount, COALESCE(r.mode,'')
	        FROM receipts r LEFT JOIN customers c ON c.id=r.customer_id
	        WHERE date(r.receipt_date)=date(?) ORDER BY r.id
	    """;
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(qr)) {
	        ps.setString(1, d);
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                String party = rs.getString(2) == null ? "Cash Customer" : rs.getString(2);
	                double amt = rs.getDouble(4);
	                String key = "SALE|" + party.trim() + "|" + String.format("%.2f", amt);
	                // If a sale with same party+amount exists for that day, treat this receipt as the auto-generated receipt and SKIP it
	                if (saleKeys.contains(key)) continue;
	
	                DailyTxn t = new DailyTxn();
	                t.setDate(LocalDate.parse(rs.getString(1)));
	                t.setType("RECEIPT");
	                t.setParty(party);
	                // Make the ref a compact readable string: amount + mode + notes
	                String notes = rs.getString(3) == null ? "" : rs.getString(3);
	                String mode = rs.getString(5) == null ? "" : rs.getString(5);
	                t.setRef((String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes)).trim());
	                t.setAmount(amt);
	                t.setDebit(t.getAmount());
	                out.add(t);
	            }
	        }
	    } catch (SQLException e) { throw new RuntimeException(e); }
	
	    // Payments (money out) - skip those that appear to be auto-generated for purchases
	    String qy = """
	        SELECT p.payment_date, s.name party, COALESCE(p.notes,''), p.amount, COALESCE(p.mode,'')
	        FROM payments p JOIN suppliers s ON s.id=p.supplier_id
	        WHERE date(p.payment_date)=date(?) ORDER BY p.id
	    """;
	    try (Connection c = Database.getInstance().getConnection();
	         PreparedStatement ps = c.prepareStatement(qy)) {
	        ps.setString(1, d);
	        try (ResultSet rs = ps.executeQuery()) {
	            while (rs.next()) {
	                String party = rs.getString(2);
	                double amt = rs.getDouble(4);
	                String key = "PURCHASE|" + (party == null ? "" : party.trim()) + "|" + String.format("%.2f", amt);
	                // If a purchase with same supplier+amount exists for that day, treat this payment as the auto-generated payment and SKIP it
	                if (purchKeys.contains(key)) continue;
	
	                DailyTxn t = new DailyTxn();
	                t.setDate(LocalDate.parse(rs.getString(1)));
	                t.setType("PAYMENT");
	                t.setParty(party);
	                String notes = rs.getString(3) == null ? "" : rs.getString(3);
	                String mode = rs.getString(5) == null ? "" : rs.getString(5);
	                t.setRef((String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes)).trim());
	                t.setAmount(amt);
	                t.setCredit(t.getAmount());
	                out.add(t);
	            }
	        }
	    } catch (SQLException e) { throw new RuntimeException(e); }
	
	    // sort for neatness
	    out.sort((a,b)->{
	        int dcmp = a.getDate().compareTo(b.getDate());
	        if (dcmp!=0) return dcmp;
	        return a.getType().compareTo(b.getType());
	    });
	    return out;
	}
    
 // ------------------ New methods for daily report ------------------

    /**
     * Returns list of DailyTxn entries representing invoices (sales & purchases) for the day.
     * SALE / PURCHASE types. For invoices we populate amount and set debit/credit depending on payment_status.
     */
    public List<DailyTxn> dailyInvoices(LocalDate day) {
        String d = day.toString();
        List<DailyTxn> out = new ArrayList<>();

        // Sales: include payment_status so we can mark Paid vs On Credit
        String qs = """
            SELECT s.invoice_date,
                   COALESCE(c.name,'Cash Customer') party,
                   s.invoice_no,
                   s.grand_total,
                   COALESCE(s.payment_status,'') payment_status
            FROM sales s LEFT JOIN customers c ON c.id=s.customer_id
            WHERE coalesce(s.status,'ACTIVE')='ACTIVE' AND date(s.invoice_date)=date(?) ORDER BY s.id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(qs)) {
            ps.setString(1, d);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DailyTxn t = new DailyTxn();
                    t.setDate(LocalDate.parse(rs.getString(1)));
                    t.setType("SALE");
                    t.setParty(rs.getString(2));
                    t.setRef(rs.getString(3)); // invoice_no
                    t.setAmount(rs.getDouble(4));
                    String payStatus = rs.getString(5);
                    if ("PAID".equalsIgnoreCase(payStatus)) {
                        t.setDebit(t.getAmount()); // money in (already paid)
                    } else {
                        // credit sale: leave debit = 0
                    }
                    out.add(t);
                }
            }
        } catch (SQLException e) { throw new RuntimeException(e); }

        // Purchases
        String qp = """
            SELECT p.invoice_date,
                   s.name party,
                   p.invoice_no,
                   p.grand_total,
                   COALESCE(p.payment_status,'') payment_status
            FROM purchases p JOIN suppliers s ON s.id=p.supplier_id
            WHERE coalesce(p.status,'ACTIVE')='ACTIVE' AND date(p.invoice_date)=date(?) ORDER BY p.id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(qp)) {
            ps.setString(1, d);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DailyTxn t = new DailyTxn();
                    t.setDate(LocalDate.parse(rs.getString(1)));
                    t.setType("PURCHASE");
                    t.setParty(rs.getString(2));
                    t.setRef(rs.getString(3)); // invoice_no
                    t.setAmount(rs.getDouble(4));
                    String payStatus = rs.getString(5);
                    if ("PAID".equalsIgnoreCase(payStatus)) {
                        t.setCredit(t.getAmount()); // money out (already paid)
                    } else {
                        // purchase on credit: leave credit = 0
                    }
                    out.add(t);
                }
            }
        } catch (SQLException e) { throw new RuntimeException(e); }

        // sort for neatness: date then type
        out.sort((a,b) -> {
            int dcmp = a.getDate().compareTo(b.getDate());
            if (dcmp != 0) return dcmp;
            return a.getType().compareTo(b.getType());
        });
        return out;
    }

    /**
     * Returns list of DailyTxn entries representing actual money movements (receipts & payments) for the day.
     * RECEIPT / PAYMENT types. Ref uses voucher_no when present; fallback to "amount via mode - notes".
     */
    public List<DailyTxn> dailyMoneyFlow(LocalDate day) {
        String d = day.toString();
        List<DailyTxn> out = new ArrayList<>();

        // Receipts
        String qr = """
            SELECT r.receipt_date,
                   COALESCE(c.name,'Cash Customer') party,
                   COALESCE(r.voucher_no, '') voucher_no,
                   r.amount,
                   COALESCE(r.mode,'') mode,
                   COALESCE(r.notes,'') notes
            FROM receipts r LEFT JOIN customers c ON c.id=r.customer_id
            WHERE date(r.receipt_date)=date(?) ORDER BY r.id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(qr)) {
            ps.setString(1, d);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DailyTxn t = new DailyTxn();
                    t.setDate(LocalDate.parse(rs.getString(1)));
                    t.setType("RECEIPT");
                    t.setParty(rs.getString(2));
                    String voucher = rs.getString(3);
                    double amt = rs.getDouble(4);
                    String mode = rs.getString(5);
                    String notes = rs.getString(6);
                    String ref = (voucher != null && !voucher.isBlank())
                            ? voucher + (mode.isBlank() && notes.isBlank() ? "" : " - " + (mode.isBlank() ? notes : mode + (notes.isBlank() ? "" : " / " + notes)))
                            : (String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes));
                    t.setRef(ref);
                    t.setAmount(amt);
                    t.setDebit(amt); // money in
                    out.add(t);
                }
            }
        } catch (SQLException e) { throw new RuntimeException(e); }

        // Payments
        String qy = """
            SELECT p.payment_date,
                   s.name party,
                   COALESCE(p.voucher_no, '') voucher_no,
                   p.amount,
                   COALESCE(p.mode,'') mode,
                   COALESCE(p.notes,'') notes
            FROM payments p JOIN suppliers s ON s.id=p.supplier_id
            WHERE date(p.payment_date)=date(?) ORDER BY p.id
        """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(qy)) {
            ps.setString(1, d);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DailyTxn t = new DailyTxn();
                    t.setDate(LocalDate.parse(rs.getString(1)));
                    t.setType("PAYMENT");
                    t.setParty(rs.getString(2));
                    String voucher = rs.getString(3);
                    double amt = rs.getDouble(4);
                    String mode = rs.getString(5);
                    String notes = rs.getString(6);
                    String ref = (voucher != null && !voucher.isBlank())
                            ? voucher + (mode.isBlank() && notes.isBlank() ? "" : " - " + (mode.isBlank() ? notes : mode + (notes.isBlank() ? "" : " / " + notes)))
                            : (String.format("%.2f", amt) + (mode.isBlank() ? "" : " via " + mode) + (notes.isBlank() ? "" : " - " + notes));
                    t.setRef(ref);
                    t.setAmount(amt);
                    t.setCredit(amt); // money out
                    out.add(t);
                }
            }
        } catch (SQLException e) { throw new RuntimeException(e); }

        // sort money flow by date then type
        out.sort((a,b)->{
            int dcmp = a.getDate().compareTo(b.getDate());
            if (dcmp!=0) return dcmp;
            return a.getType().compareTo(b.getType());
        });
        return out;
    }

}