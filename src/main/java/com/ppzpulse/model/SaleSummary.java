package com.ppzpulse.model;

import java.time.LocalDate;

public class SaleSummary {
    private Integer id;
    private String customerName;       // may be "Cash Customer"
    private String invoiceNo;
    private LocalDate invoiceDate;
    private double taxableAmount, cgstAmount, sgstAmount, igstAmount, utgstAmount, grandTotal;
    private String paymentMode;
    private String status;            // ACTIVE / CANCELLED
    private String cancelReason;      // <-- added

    public Integer getId() { return id; }               public void setId(Integer id) { this.id = id; }
    public String getCustomerName() { return customerName; } public void setCustomerName(String s) { this.customerName = s; }
    public String getInvoiceNo() { return invoiceNo; }  public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDate getInvoiceDate() { return invoiceDate; } public void setInvoiceDate(LocalDate d) { this.invoiceDate = d; }
    public double getTaxableAmount() { return taxableAmount; } public void setTaxableAmount(double v) { this.taxableAmount = v; }
    public double getCgstAmount() { return cgstAmount; } public void setCgstAmount(double v) { this.cgstAmount = v; }
    public double getSgstAmount() { return sgstAmount; } public void setSgstAmount(double v) { this.sgstAmount = v; }
    public double getIgstAmount() { return igstAmount; } public void setIgstAmount(double v) { this.igstAmount = v; }
    public double getUtgstAmount() { return utgstAmount; } public void setUtgstAmount(double v) { this.utgstAmount = v; }
    public double getGrandTotal() { return grandTotal; } public void setGrandTotal(double v) { this.grandTotal = v; }
    public String getPaymentMode() { return paymentMode; } public void setPaymentMode(String m) { this.paymentMode = m; }
    public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }

    // new getter/setter for cancel reason
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
}