package com.ppzpulse.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.ppzpulse.model.Sale;
import com.ppzpulse.model.SaleItem;
import com.ppzpulse.model.ShopSettings;
import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.util.NumberToWordsIndian;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class PdfService {

    private final ShopSettingsDao shopDao = new ShopSettingsDao();
    private static final String BASE_DIR = System.getProperty("user.home") + File.separator + "PPZ_App_Data";

    // ================== INVOICE ==================
    public String generateInvoice(Sale s) {
        return generateInvoice(s, false);
    }

    public String generateInvoice(Sale s, boolean duplicateCopy) {
	    String html = loadTemplate("/templates/invoice.html");
	    ShopSettings shop = shopDao.get();
	
	    String billingGstinPart =
	            (s.getBillingGstin() == null || s.getBillingGstin().isBlank())
	            ? ""
	            : "GSTIN: " + safe(s.getBillingGstin()) + " | ";
	
	    // Always show date only (dd-MMM-yyyy). Ignore any invoice_time — user requested date-only.
	    String invoiceDateOnly = "";
	    try {
	        if (s.getInvoiceDate() != null) {
	            invoiceDateOnly = s.getInvoiceDate().format(DateTimeFormatter.ofPattern("yyyy-mm-dd"));
	        }
	    } catch (Exception e) {
	        // fallback to ISO if any unexpected type
	        try {
	            invoiceDateOnly = s.getInvoiceDate().toString();
	        } catch (Exception ignored) {}
	    }
	
	 // Build GST rows: if IGST > 0 show only IGST, otherwise show CGST + SGST/UTGST
	    String gstRows;
	    double igstTotal = s.getIgstAmount();
	    double cgstTotal = s.getCgstAmount();
	    double sgstutTotal = s.getSgstAmount() + s.getUtgstAmount();

	    if (Math.abs(igstTotal) > 1e-9) { // IGST applicable
	        gstRows = "<tr><td class='right'><b>IGST:</b></td><td class='right'>" 
	                + money(igstTotal) + "</td></tr>";
	    } else {
	        gstRows = "<tr><td class='right'><b>CGST:</b></td><td class='right'>" 
	                + money(cgstTotal) + "</td></tr>"
	               + "<tr><td class='right'><b>SGST:</b></td><td class='right'>" 
	                + money(sgstutTotal) + "</td></tr>";
	    }
	    
	    html = html.replace("{{shop_name}}", safe(shop.getShopName()))
	            .replace("{{shop_address}}", safe(nz(shop.getAddress())))
	            .replace("{{shop_gstin}}", safe(nz(shop.getGstin())))
	            .replace("{{invoice_no}}", safe(s.getInvoiceNo()))
	            .replace("{{invoice_date}}", invoiceDateOnly)
	            .replace("{{gst_mode}}", safe(s.getGstMode()))
	            .replace("{{billing_name}}", safe(s.getBillingName()))
	            .replace("{{billing_phone}}", safe(nz(s.getBillingPhone())))
	            .replace("{{billing_address}}", safe(nz(s.getBillingAddress())))
	            .replace("{{billing_gstin_part}}", billingGstinPart)
	            .replace("{{billing_state}}", safe(nz(s.getBillingStateCode())))
	            .replace("{{rows}}", buildRows(s))
	            .replace("{{taxable}}", money(s.getTaxableAmount()))
	            .replace("{{gst_rows}}", gstRows)
	            .replace("{{round_off}}", money(s.getRoundOff()))
	            .replace("{{grand}}", money(s.getGrandTotal()))
	            .replace("{{amount_words}}", safe(NumberToWordsIndian.toWords(s.getGrandTotal())))
	            .replace("{{shipto_name}}", safe(nz(s.getShiptoName())))
	            .replace("{{shipto_address}}", safe(nz(s.getShiptoAddress())))
	            .replace("{{shipto_state}}", safe(nz(s.getShiptoStateCode())))
	            .replace("{{payment_status}}", safe(nz(s.getPaymentStatus())))
	            .replace("{{payment_mode}}", (s.getPaymentMode() == null || s.getPaymentMode().isBlank())
	                    ? ""
	                    : "<div><b>Payment Mode:</b> " + safe(s.getPaymentMode()) + "</div>")
	            .replace("{{bank_details}}", formatBankDetails(shop.getBankDetails()))
	    		.replace("{{shipto_phone}}", safe(nz(s.getShiptoPhone())));
	
	    if (duplicateCopy) {
	        html = html.replace("{{duplicate}}",
	                "<div style='text-align:center;color:black;font-size:16px;font-weight:bold;'>DUPLICATE COPY</div>");
	    } else {
	        html = html.replace("{{duplicate}}", "");
	    }
	    
	 // ===== inside generateInvoice(Sale s, boolean duplicateCopy) after html replacements =====

	 // Determine cancelled status, reason, timestamp (safe via reflection)
	 boolean isCancelled = false;
	 String cancelReason = "";
	 String cancelledAt = "";
	 try {
	     try {
	         java.lang.reflect.Method m = s.getClass().getMethod("getStatus");
	         Object val = m.invoke(s);
	         isCancelled = val != null && "CANCELLED".equalsIgnoreCase(val.toString());
	     } catch (NoSuchMethodException ignored) {}

	     if (isCancelled) {
	         try {
	             java.lang.reflect.Method m2 = s.getClass().getMethod("getCancelReason");
	             Object r = m2.invoke(s);
	             cancelReason = (r == null) ? "" : r.toString();
	         } catch (NoSuchMethodException ignored) {}

	         try {
	             java.lang.reflect.Method m3 = s.getClass().getMethod("getCancelledAt");
	             Object t = m3.invoke(s);
	             cancelledAt = (t == null) ? "" : t.toString();
	         } catch (NoSuchMethodException ignored) {}
	     }
	 } catch (Exception ignore) {}

	 // Inject CANCELLED watermark/banner if cancelled
	// Inject watermark (always prepend so it's visible even if no <body>)
	 if (isCancelled) {
		    // watermark HTML
		    String watermark = "<div style='position:fixed;top:35%;left:0;width:100%;text-align:center;"
		            + "font-size:72px;font-weight:bold;color:red;opacity:0.16;z-index:9999;"
		            + "transform:rotate(-25deg);pointer-events:none;'>CANCELLED</div>";

		    // small cancel details banner
		    String details = "";
		    if (!cancelledAt.isBlank()) details += escape(cancelledAt);
		    if (!cancelReason.isBlank()) details += (details.isBlank() ? "" : " — ") + escape(cancelReason);
		    String banner = "";
		    if (!details.isBlank()) {
		        banner = "<div style='width:100%;text-align:center;font-size:12px;color:#a00;"
		                + "margin-top:8px;font-weight:bold;'>Cancelled: " + details + "</div>";
		    }

		    // We will insert watermark (and banner) in a *safe* place:
		    // 1) after <!DOCTYPE ...> if present
		    // 2) otherwise after opening <html ...> tag if present
		    // 3) otherwise after opening <body ...> tag if present (prefer body for visual placement)
		    // 4) fallback: prepend (only if none of the above exist)
		    String lower = html.toLowerCase();

		    int insertPos = -1;
		    // try doctype end position
		    int doctypeIdx = lower.indexOf("<!doctype");
		    if (doctypeIdx >= 0) {
		        int doctypeEnd = lower.indexOf(">", doctypeIdx);
		        if (doctypeEnd > doctypeIdx) insertPos = doctypeEnd + 1;
		    }

		    // if doctype not found, try html tag
		    if (insertPos < 0) {
		        java.util.regex.Matcher mHtml = java.util.regex.Pattern.compile("(?i)<html[^>]*>").matcher(html);
		        if (mHtml.find()) insertPos = mHtml.end();
		    }

		    // prefer body if present (banner should appear inside body if possible)
		    java.util.regex.Matcher mBody = java.util.regex.Pattern.compile("(?i)<body[^>]*>").matcher(html);
		    if (mBody.find()) {
		        insertPos = mBody.end();
		    }

		    if (insertPos >= 0 && insertPos <= html.length()) {
		        // insert watermark + optional banner at insertPos
		        String toInsert = watermark + (banner.isBlank() ? "" : banner);
		        html = html.substring(0, insertPos) + toInsert + html.substring(insertPos);
		    } else {
		        // last resort: prepend (but this may break XML declarations if present — kept as fallback)
		        html = watermark + (banner.isBlank() ? "" : banner) + html;
		    }
		}

	 // Decide filename: include CANCELLED suffix for cancelled non-duplicate invoices
	 LocalDate d = s.getInvoiceDate();
	 String targetDir = BASE_DIR + File.separator + "invoices" + File.separator + d.getYear()
	         + File.separator + String.format("%02d", d.getMonthValue())
	         + File.separator + String.format("%02d", d.getDayOfMonth());
	 ensureDir(targetDir);

	 String baseFilename;
	 if (duplicateCopy) {
	     baseFilename = s.getInvoiceNo() + "_duplicate";
	 } else {
	     baseFilename = s.getInvoiceNo();
	 }
	 if (isCancelled && !duplicateCopy) {
	     baseFilename = baseFilename + "_CANCELLED";
	 }

	 String filename = baseFilename + ".pdf";
	 filename = filename.replaceAll("[\\\\/:*?\"<>|]", "_");

	 String outPath = targetDir + File.separator + filename;
	 renderPdf(html, outPath);
	 return outPath;
    }

    private String buildRows(Sale s) {
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (SaleItem it : s.getItems()) {
            double sgstutAmt = it.getSgstAmount() + it.getUtgstAmount();
            double totalTax  = it.getCgstAmount() + sgstutAmt + it.getIgstAmount();
            String hsn       = nz(it.getHsnCode());

            sb.append("<tr>");

            // #
            sb.append("<td>").append(i++).append("</td>");

            // Description + HSN (on the next line, smaller)
            sb.append("<td><div class='desc'>")
              .append(escape(it.getDescription()));
            if (!hsn.isBlank()) {
                sb.append("<span class='hsn'>HSN: ").append(escape(hsn)).append("</span>");
            }
            sb.append("</div></td>");

            // Qty, Rate, Disc, Taxable
            sb.append("<td class='right'>").append(money(it.getQty())).append("</td>");
            sb.append("<td class='right'>").append(money(it.getUnitPrice())).append("</td>");
            sb.append("<td class='right'>").append(money(it.getDiscountAmount())).append("</td>");
            sb.append("<td class='right'>").append(money(it.getTaxableValue())).append("</td>");

            // GST (total tax amount + rate breakdown)
            sb.append("<td class='right gst'>")
              .append(money(totalTax))
              .append("<span class='rate'>(");
            if (it.getIgstAmount() > 0.0) {
                sb.append("IGST ").append(fmtRate(it.getIgstRate())).append("%");
            } else if (it.getUtgstAmount() > 0.0) {
                sb.append("CGST ").append(fmtRate(it.getCgstRate())).append("% + UTGST ").append(fmtRate(it.getUtgstRate())).append("%");
            } else {
                sb.append("CGST ").append(fmtRate(it.getCgstRate())).append("% + SGST ").append(fmtRate(it.getSgstRate())).append("%");
            }
            sb.append(")</span></td>");

            // Line Total
            sb.append("<td class='right'>").append(money(it.getLineTotal())).append("</td>");

            sb.append("</tr>");
        }
        return sb.toString();
    }

    // Format GST rate nicely (no trailing .00 if integer)
    private static String fmtRate(double r) {
        if (Math.abs(r - Math.rint(r)) < 1e-9) {
            return String.format("%.0f", r);
        } else {
            return String.format("%.2f", r);
        }
    }

 // ================== RECEIPT VOUCHER ==================
    // --- RECEIPT VOUCHER: compatibility method (keeps old signature) ---
	public String generateReceiptVoucher(String voucherNo, LocalDate date,
	                                     String customer, String customerAddress,
	                                     String customerPhone, String customerGstin,
	                                     double amount, String mode, String notes) {
	    // call the new overload with current time
	    return generateReceiptVoucher(voucherNo, date, java.time.LocalDateTime.now(),
	            customer, customerAddress, customerPhone, customerGstin,
	            amount, mode, notes);
	}
	
	// --- RECEIPT VOUCHER: new overload that accepts a LocalDateTime ---
	public String generateReceiptVoucher(String voucherNo, LocalDate date, java.time.LocalDateTime time,
	                                     String customer, String customerAddress,
	                                     String customerPhone, String customerGstin,
	                                     double amount, String mode, String notes) {
	    String html = loadTemplate("/templates/receipt.html");
	    ShopSettings shop = shopDao.get();
	
	    String timeStr = (time == null) ? "" : time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
	
	    html = html.replace("{{shop_name}}", safe(shop.getShopName()))
	            .replace("{{shop_address}}", safe(nz(shop.getAddress())))
	            .replace("{{shop_gstin}}", safe(nz(shop.getGstin())))
	            .replace("{{voucher_no}}", safe(voucherNo))
	            .replace("{{date}}", date == null ? "" : date.toString())
	            .replace("{{time}}", timeStr)
	            .replace("{{mode}}", safe(nz(mode)))
	            .replace("{{customer}}", safe(customer))
	            .replace("{{customer_address}}", safe(nz(customerAddress)))
	            .replace("{{customer_phone}}", safe(nz(customerPhone)))
	            .replace("{{customer_gstin}}", customerGstin == null || customerGstin.isBlank()
	                    ? "" : "GSTIN: " + safe(customerGstin))
	            .replace("{{amount}}", money(amount))
	            .replace("{{amount_words}}", safe(NumberToWordsIndian.toWords(amount)))
	            .replace("{{notes}}", safe(nz(notes)))
	            .replace("{{bank_details}}", formatBankDetails(shop.getBankDetails()));
	
	    String targetDir = BASE_DIR + File.separator + "receipts"
	            + File.separator + date.getYear()
	            + File.separator + String.format("%02d", date.getMonthValue());
	    ensureDir(targetDir);
	
	    String outPath = targetDir + File.separator + voucherNo + ".pdf";
	    renderPdf(html, outPath);
	    return outPath;
	}
	
	// --- PAYMENT VOUCHER: compatibility method (keeps old signature) ---
	public String generatePaymentVoucher(String voucherNo, LocalDate date,
	                                     String supplier, String supplierAddress,
	                                     String supplierPhone, String supplierGstin,
	                                     double amount, String mode, String notes) {
	    // call the new overload with current time
	    return generatePaymentVoucher(voucherNo, date, java.time.LocalDateTime.now(),
	            supplier, supplierAddress, supplierPhone, supplierGstin,
	            amount, mode, notes);
	}
	
	// --- PAYMENT VOUCHER: new overload that accepts a LocalDateTime ---
	public String generatePaymentVoucher(String voucherNo, LocalDate date, java.time.LocalDateTime time,
	                                     String supplier, String supplierAddress,
	                                     String supplierPhone, String supplierGstin,
	                                     double amount, String mode, String notes) {
	    String html = loadTemplate("/templates/payment.html");
	    ShopSettings shop = shopDao.get();
	
	    String timeStr = (time == null) ? "" : time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
	
	    html = html.replace("{{shop_name}}", safe(shop.getShopName()))
	            .replace("{{shop_address}}", safe(nz(shop.getAddress())))
	            .replace("{{shop_gstin}}", safe(nz(shop.getGstin())))
	            .replace("{{voucher_no}}", safe(voucherNo))
	            .replace("{{date}}", date == null ? "" : date.toString())
	            .replace("{{time}}", timeStr)
	            .replace("{{mode}}", safe(nz(mode)))
	            .replace("{{supplier}}", safe(supplier))
	            .replace("{{supplier_address}}", safe(nz(supplierAddress)))
	            .replace("{{supplier_phone}}", safe(nz(supplierPhone)))
	            .replace("{{supplier_gstin}}", supplierGstin == null || supplierGstin.isBlank()
	                    ? "" : "GSTIN: " + safe(supplierGstin))
	            .replace("{{amount}}", money(amount))
	            .replace("{{amount_words}}", safe(NumberToWordsIndian.toWords(amount)))
	            .replace("{{notes}}", safe(nz(notes)))
	            .replace("{{bank_details}}", formatBankDetails(shop.getBankDetails()));
	
	    String targetDir = BASE_DIR + File.separator + "payments"
	            + File.separator + date.getYear()
	            + File.separator + String.format("%02d", date.getMonthValue());
	    ensureDir(targetDir);
	
	    String outPath = targetDir + File.separator + voucherNo + ".pdf";
	    renderPdf(html, outPath);
	    return outPath;
	}

    // ================== INTERNAL UTILS ==================
    private void renderPdf(String html, String outPath) {
        try (OutputStream os = new FileOutputStream(outPath)) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(os);
            builder.run();
        } catch (Exception e) {
            throw new RuntimeException("Failed to render PDF: " + e.getMessage(), e);
        }
    }

    private static void ensureDir(String dirPath) {
        File dir = new File(dirPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new RuntimeException("Cannot create directory: " + dirPath);
        }
    }

    private static String loadTemplate(String resourcePath) {
        try (InputStream in = PdfService.class.getResourceAsStream(resourcePath)) {
            if (in == null) throw new IllegalStateException("Template not found: " + resourcePath);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load template", e);
        }
    }

    private static String money(double v) {
        return String.format("%.2f", v);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String safe(String s) {
        return escape(nz(s));
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
    
    private static String formatBankDetails(String s) {
        if (s == null || s.isBlank()) return "";
        // split by comma and join with <br/>
        String[] parts = s.split("\\s*,\\s*");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!p.isBlank()) {
                sb.append(escape(p)).append("<br/>");
            }
        }
        return sb.toString();
    }
}