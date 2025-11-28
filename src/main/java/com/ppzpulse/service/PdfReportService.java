package com.ppzpulse.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.ppzpulse.dao.ReportDao;
import com.ppzpulse.dao.LedgerDao;
import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class PdfReportService {

    private static final String BASE_DIR = System.getProperty("user.home") + File.separator + "PPZ_App_Data" + File.separator + "reports";
    private final ShopSettingsDao shopDao = new ShopSettingsDao();
    private final ReportDao reportDao = new ReportDao();
    private final LedgerDao ledgerDao = new LedgerDao();

    // ==== Daily Detail ====
    public String generateDailyDetail(LocalDate day) {
	    ShopSettings shop = shopDao.get();
	    String template = load("/templates/daily_report.html"); // new template (see step 3)
	    List<DailyTxn> invoices = reportDao.dailyInvoices(day);     // sales & purchases
	    List<DailyTxn> money = reportDao.dailyMoneyFlow(day);       // receipts & payments
	
	    // Build Invoices (Sales & Purchases) section
	    StringBuilder invRows = new StringBuilder();
	    double invSalesTotal = 0.0, invPurchTotal = 0.0;
	    for (DailyTxn t : invoices) {
	        if ("SALE".equals(t.getType())) {
	            String status = (t.getDebit() > 0) ? "Sale (Paid)" : "Sale (On Credit)";
	            invRows.append("<tr>")
	                   .append("<td>").append(esc(t.getDate().toString())).append("</td>")
	                   .append("<td>").append(esc(nz(t.getParty()))).append("</td>")
	                   .append("<td>").append(esc(nz(t.getRef()))).append("</td>")
	                   .append("<td class='right'>").append(money(t.getAmount())).append("</td>")
	                   .append("<td>").append(esc(status)).append("</td>")
	                   .append("</tr>");
	            invSalesTotal += t.getAmount();
	        } else if ("PURCHASE".equals(t.getType())) {
	            String status = (t.getCredit() > 0) ? "Purchase (Paid)" : "Purchase (On Credit)";
	            invRows.append("<tr>")
	                   .append("<td>").append(esc(t.getDate().toString())).append("</td>")
	                   .append("<td>").append(esc(nz(t.getParty()))).append("</td>")
	                   .append("<td>").append(esc(nz(t.getRef()))).append("</td>")
	                   .append("<td class='right'>").append(money(t.getAmount())).append("</td>")
	                   .append("<td>").append(esc(status)).append("</td>")
	                   .append("</tr>");
	            invPurchTotal += t.getAmount();
	        }
	    }
	
	    if (invRows.length() == 0) {
	        invRows.append("<tr><td colspan='5' style='text-align:center;'>No invoices today</td></tr>");
	    } else {
	        // append totals rows (merge Amount+Status cols into one)
	        invRows.append("<tr>")
	               .append("<td colspan='4' class='right'><b>Sales Total</b></td>")
	               .append("<td class='right'><b>").append(money(invSalesTotal)).append("</b></td>")
	               .append("</tr>");
	        invRows.append("<tr>")
	               .append("<td colspan='4' class='right'><b>Purchases Total</b></td>")
	               .append("<td class='right'><b>").append(money(invPurchTotal)).append("</b></td>")
	               .append("</tr>");
	    }
	
	    // Build Money Flow section (Receipts & Payments)
	    StringBuilder moneyRows = new StringBuilder();
	    double moneyReceived = 0.0, moneySent = 0.0;
	    for (DailyTxn t : money) {
	        if ("RECEIPT".equals(t.getType())) {
	            moneyRows.append("<tr>")
	                     .append("<td>").append(esc(t.getDate().toString())).append("</td>")
	                     .append("<td>").append(esc(nz(t.getParty()))).append("</td>")
	                     .append("<td>").append(esc(nz(t.getRef()))).append("</td>")
	                     .append("<td class='right'>").append(money(t.getAmount())).append("</td>")
	                     .append("<td>").append("Money Received").append("</td>")
	                     .append("</tr>");
	            moneyReceived += t.getAmount();
	        } else if ("PAYMENT".equals(t.getType())) {
	            moneyRows.append("<tr>")
	                     .append("<td>").append(esc(t.getDate().toString())).append("</td>")
	                     .append("<td>").append(esc(nz(t.getParty()))).append("</td>")
	                     .append("<td>").append(esc(nz(t.getRef()))).append("</td>")
	                     .append("<td class='right'>").append(money(t.getAmount())).append("</td>")
	                     .append("<td>").append("Money Sent").append("</td>")
	                     .append("</tr>");
	            moneySent += t.getAmount();
	        }
	    }
	
	    if (moneyRows.length() == 0) {
	        moneyRows.append("<tr><td colspan='5' style='text-align:center;'>No receipts or payments today</td></tr>");
	    } else {
	        // totals (merge Amount+Transaction cols into one)
	        moneyRows.append("<tr>")
	                 .append("<td colspan='4' class='right'><b>Money Received Total</b></td>")
	                 .append("<td class='right'><b>").append(money(moneyReceived)).append("</b></td>")
	                 .append("</tr>");
	        moneyRows.append("<tr>")
	                 .append("<td colspan='4' class='right'><b>Money Sent Total</b></td>")
	                 .append("<td class='right'><b>").append(money(moneySent)).append("</b></td>")
	                 .append("</tr>");
	    }
	
	    String html = template
	            .replace("{{shop_name}}", esc(nz(shop.getShopName())))
	            .replace("{{shop_gstin}}", esc(nz(shop.getGstin())))
	            .replace("{{day}}", day.toString())
	            .replace("{{invoices_rows}}", invRows.toString())
	            .replace("{{invoices_sales_total}}", money(invSalesTotal))
	            .replace("{{invoices_purch_total}}", money(invPurchTotal))
	            .replace("{{money_rows}}", moneyRows.toString())
	            .replace("{{money_received_total}}", money(moneyReceived))
	            .replace("{{money_sent_total}}", money(moneySent));
	
	    String out = dirFor(day) + File.separator + "daily-" + day + ".pdf";
	    render(html, out);
	    return out;
	}

	// ==== Customer Statement ====
	public String generateCustomerStatement(Customer cust, LocalDate from, LocalDate to) {
	    ShopSettings shop = shopDao.get();
	    String template = load("/templates/statement.html"); // new template (below)
	
	    // Opening balance as of day before 'from'
	    LocalDate prev = from.minusDays(1);
	    double opening = ledgerDao.customerOutstanding(cust.getId(), prev); // positive => customer owes shop
	
	    // Section A: invoices
	    List<LedgerEntry> invoices = ledgerDao.customerInvoices(cust.getId(), from, to);
	    StringBuilder invRows = new StringBuilder();
	    double invTotal = 0.0;
	    for (LedgerEntry e : invoices) {
	        invRows.append("<tr>")
	               .append("<td>").append(esc(e.getDate().toString())).append("</td>")
	               .append("<td>").append(esc(nz(e.getRef()))).append("</td>")
	               .append("<td class='right'>").append(money(e.getDebit())).append("</td>")
	               .append("<td>").append(e.getDebit() > 0 ? "Sale" : "").append("</td>")
	               .append("</tr>");
	        invTotal += e.getDebit();
	    }
	    if (invRows.length() == 0) {
	        invRows.append("<tr><td colspan='4' style='text-align:center;'>No invoices in range</td></tr>");
	    } else {
	        // merged totals: label spans first 3 cols, total in last column
	        invRows.append("<tr>")
	               .append("<td colspan='3' class='right'><b>Invoices Total</b></td>")
	               .append("<td class='right'><b>").append(money(invTotal)).append("</b></td>")
	               .append("</tr>");
	    }
	
	    // Section B: money flow (receipts)
	    List<LedgerEntry> receipts = ledgerDao.customerMoneyFlow(cust.getId(), from, to);
	    StringBuilder moneyRows = new StringBuilder();
	    double receivedTotal = 0.0;
	    for (LedgerEntry e : receipts) {
	        moneyRows.append("<tr>")
	                 .append("<td>").append(esc(e.getDate().toString())).append("</td>")
	                 .append("<td>").append(esc(nz(e.getRef()))).append("</td>")
	                 .append("<td class='right'>").append(money(e.getDebit())).append("</td>")
	                 .append("<td>").append("Money Received").append("</td>")
	                 .append("</tr>");
	        receivedTotal += e.getDebit();
	    }
	    if (moneyRows.length() == 0) {
	        moneyRows.append("<tr><td colspan='4' style='text-align:center;'>No receipts in range</td></tr>");
	    } else {
	        // merged totals: label spans first 3 cols, total in last column
	        moneyRows.append("<tr>")
	                 .append("<td colspan='3' class='right'><b>Money Received Total</b></td>")
	                 .append("<td class='right'><b>").append(money(receivedTotal)).append("</b></td>")
	                 .append("</tr>");
	    }
	
	    // Closing balance: opening + invoices - receipts
	    double closing = round2(opening + invTotal - receivedTotal);
	
	    String html = template
	            .replace("{{shop_name}}", esc(nz(shop.getShopName())))
	            .replace("{{shop_gstin}}", esc(nz(shop.getGstin())))
	            .replace("{{party_type}}", "Customer")
	            .replace("{{party_name}}", esc(nz(cust.getName())))
	            .replace("{{from}}", from.toString())
	            .replace("{{to}}", to.toString())
	            .replace("{{opening_balance}}", money(opening))
	            .replace("{{invoices_rows}}", invRows.toString())
	            .replace("{{invoices_total}}", money(invTotal))
	            .replace("{{money_rows}}", moneyRows.toString())
	            .replace("{{money_received_total}}", money(receivedTotal))
	            .replace("{{closing_balance}}", money(closing));
	
	    String out = dirFor(to) + File.separator + "statement-customer-" + safeFile(cust.getName()) + "-" + from + "_to_" + to + ".pdf";
	    render(html, out);
	    return out;
	}
	
	// ==== Supplier Statement ====
	public String generateSupplierStatement(Supplier sup, LocalDate from, LocalDate to) {
	    ShopSettings shop = shopDao.get();
	    String template = load("/templates/statement.html"); // same template adapted for Supplier
	
	    // Opening balance as of day before 'from'
	    LocalDate prev = from.minusDays(1);
	    double opening = ledgerDao.supplierOutstanding(sup.getId(), prev); // positive => shop owes supplier
	
	    // Section A: invoices (purchases)
	    List<LedgerEntry> invoices = ledgerDao.supplierInvoices(sup.getId(), from, to);
	    StringBuilder invRows = new StringBuilder();
	    double invTotal = 0.0;
	    for (LedgerEntry e : invoices) {
	        invRows.append("<tr>")
	               .append("<td>").append(esc(e.getDate().toString())).append("</td>")
	               .append("<td>").append(esc(nz(e.getRef()))).append("</td>")
	               .append("<td class='right'>").append(money(e.getCredit())).append("</td>")
	               .append("<td>").append(e.getCredit() > 0 ? "Purchase" : "").append("</td>")
	               .append("</tr>");
	        invTotal += e.getCredit();
	    }
	    if (invRows.length() == 0) {
	        invRows.append("<tr><td colspan='4' style='text-align:center;'>No invoices in range</td></tr>");
	    } else {
	        // merged totals: label spans first 3 cols, total in last column
	        invRows.append("<tr>")
	               .append("<td colspan='3' class='right'><b>Invoices Total</b></td>")
	               .append("<td class='right'><b>").append(money(invTotal)).append("</b></td>")
	               .append("</tr>");
	    }
	
	    // Section B: money flow (payments)
	    List<LedgerEntry> payments = ledgerDao.supplierMoneyFlow(sup.getId(), from, to);
	    StringBuilder moneyRows = new StringBuilder();
	    double sentTotal = 0.0;
	    for (LedgerEntry e : payments) {
	        moneyRows.append("<tr>")
	                 .append("<td>").append(esc(e.getDate().toString())).append("</td>")
	                 .append("<td>").append(esc(nz(e.getRef()))).append("</td>")
	                 .append("<td class='right'>").append(money(e.getCredit())).append("</td>")
	                 .append("<td>").append("Money Sent").append("</td>")
	                 .append("</tr>");
	        sentTotal += e.getCredit();
	    }
	    if (moneyRows.length() == 0) {
	        moneyRows.append("<tr><td colspan='4' style='text-align:center;'>No payments in range</td></tr>");
	    } else {
	        // merged totals: label spans first 3 cols, total in last column
	        moneyRows.append("<tr>")
	                 .append("<td colspan='3' class='right'><b>Money Sent Total</b></td>")
	                 .append("<td class='right'><b>").append(money(sentTotal)).append("</b></td>")
	                 .append("</tr>");
	    }
	
	    // Closing balance: opening + purchases - payments
	    double closing = round2(opening + invTotal - sentTotal);
	
	    String html = template
	            .replace("{{shop_name}}", esc(nz(shop.getShopName())))
	            .replace("{{shop_gstin}}", esc(nz(shop.getGstin())))
	            .replace("{{party_type}}", "Supplier")
	            .replace("{{party_name}}", esc(nz(sup.getName())))
	            .replace("{{from}}", from.toString())
	            .replace("{{to}}", to.toString())
	            .replace("{{opening_balance}}", money(opening))
	            .replace("{{invoices_rows}}", invRows.toString())
	            .replace("{{invoices_total}}", money(invTotal))
	            .replace("{{money_rows}}", moneyRows.toString())
	            .replace("{{money_received_total}}", money(sentTotal)) // reuse placeholder name but template shows label contextually
	            .replace("{{closing_balance}}", money(closing));
	
	    String out = dirFor(to) + File.separator + "statement-supplier-" + safeFile(sup.getName()) + "-" + from + "_to_" + to + ".pdf";
	    render(html, out);
	    return out;
	}

    // ---- helpers ----
	
	private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
//    private String fillStatement(String html, String partyType, String partyName, List<LedgerEntry> rows,
//                                 ShopSettings shop, LocalDate from, LocalDate to, String outText) {
//        StringBuilder sb = new StringBuilder();
//        for (LedgerEntry e : rows) {
//            sb.append("<tr>")
//              .append("<td>").append(e.getDate()).append("</td>")
//              .append("<td>").append(esc(e.getType())).append("</td>")
//              .append("<td>").append(esc(nz(e.getRef()))).append("</td>")
//              .append("<td class='right'>").append(money(e.getDebit())).append("</td>")
//              .append("<td class='right'>").append(money(e.getCredit())).append("</td>")
//              .append("<td class='right'>").append(money(e.getRunning())).append("</td>")
//              .append("</tr>");
//        }
//        html = html.replace("{{shop_name}}", esc(nz(shop.getShopName())))
//                   .replace("{{shop_gstin}}", esc(nz(shop.getGstin())))
//                   .replace("{{party_type}}", esc(partyType))
//                   .replace("{{party_name}}", esc(nz(partyName)))
//                   .replace("{{from}}", from.toString())
//                   .replace("{{to}}", to.toString())
//                   .replace("{{rows}}", sb.toString())
//                   .replace("{{out_text}}", esc(outText));
//        return html;
//    }

    private static String dirFor(LocalDate d) {
        String path = BASE_DIR + File.separator + d.getYear()
                + File.separator + String.format("%02d", d.getMonthValue())
                + File.separator + String.format("%02d", d.getDayOfMonth());
        File f = new File(path); if (!f.exists()) f.mkdirs();
        return path;
    }

    private static void render(String html, String outPath) {
        try (OutputStream os = new FileOutputStream(outPath)) {
            PdfRendererBuilder b = new PdfRendererBuilder();
            b.useFastMode();
            b.withHtmlContent(html, null);
            b.toStream(os);
            b.run();
        } catch (Exception e) {
            throw new RuntimeException("Render report failed: " + e.getMessage(), e);
        }
    }

    private static String load(String res) {
        try (InputStream in = PdfReportService.class.getResourceAsStream(res)) {
            if (in == null) throw new IllegalStateException("Template not found: " + res);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    private static String nz(String s) { return s == null ? "" : s; }
    private static String esc(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
    private static String money(double v) { return String.format("%.2f", v); }
    private static String safeFile(String s) { return nz(s).replaceAll("[^A-Za-z0-9._-]+","_"); }
    
 // ==== Low Stock Report ====
    public String generateLowStockReport(List<Product> products) {
        ShopSettings shop = shopDao.get();
        StringBuilder rows = new StringBuilder();
        for (Product p : products) {
            rows.append("<tr>")
                .append("<td>").append(esc(nz(p.getName()))).append("</td>")
                .append("<td>").append(esc(nz(p.getHsnCode()))).append("</td>")
                .append("<td class='right'>").append(money(p.getStockQty())).append("</td>")
                .append("<td class='right'>").append(money(p.getMinStock())).append("</td>")
                .append("<td>").append(esc(nz(p.getUnit()))).append("</td>")
                .append("</tr>");
        }
        if (rows.length() == 0) {
            rows.append("<tr><td colspan='5' style='text-align:center;'>No low stock products</td></tr>");
        }

        String template = """
        	    <html><head>
        	    <style>
        	      body { font-family:sans-serif; }
        	      h2 { text-align:center; }
        	      table { width:100%; border-collapse:collapse; margin-top:10px; }
        	      th,td { border:1px solid #ccc; padding:6px; font-size:12px; }
        	      th { background:#f0f0f0; }
        	      td.right { text-align:right; }
        	    </style></head><body>
        	    <h2>Low Stock Report</h2>
        	    <p><b>{{shop_name}}</b><br/>{{shop_gstin}}</p>
        	    <table>
        	      <tr><th>Product</th><th>HSN</th><th>Stock</th><th>Min Stock</th><th>Unit</th></tr>
        	      {{rows}}
        	    </table>
        	    <p style='margin-top:20px;'>Generated on {{today}}</p>
        	    </body></html>
        	    """;

        	String html = template
        	    .replace("{{shop_name}}", esc(nz(shop.getShopName())))
        	    .replace("{{shop_gstin}}", esc(nz(shop.getGstin())))
        	    .replace("{{rows}}", rows.toString())
        	    .replace("{{today}}", LocalDate.now().format(DateTimeFormatter.ISO_DATE));

        String out = BASE_DIR + File.separator + "low_stock-" + LocalDate.now() + ".pdf";
        File dir = new File(BASE_DIR); if (!dir.exists()) dir.mkdirs();
        render(html, out);
        return out;
    }

}
