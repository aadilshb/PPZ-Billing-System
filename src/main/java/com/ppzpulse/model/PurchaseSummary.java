package com.ppzpulse.model;

import java.time.LocalDate;

public class PurchaseSummary {
    private Integer id;
    private String supplierName;
    private String invoiceNo;
    private LocalDate invoiceDate;
    private double taxableAmount, cgstAmount, sgstAmount, igstAmount, utgstAmount, grandTotal;
    private String notes;

    // cancellation / status
    private String status = "ACTIVE";
    private String cancelReason;

    // getters/setters
    public Integer getId() { return id; }                  public void setId(Integer id) { this.id = id; }
    public String getSupplierName() { return supplierName; } public void setSupplierName(String s) { this.supplierName = s; }
    public String getInvoiceNo() { return invoiceNo; }     public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDate getInvoiceDate() { return invoiceDate; } public void setInvoiceDate(LocalDate d) { this.invoiceDate = d; }
    public double getTaxableAmount() { return taxableAmount; } public void setTaxableAmount(double v) { this.taxableAmount = v; }
    public double getCgstAmount() { return cgstAmount; }   public void setCgstAmount(double v) { this.cgstAmount = v; }
    public double getSgstAmount() { return sgstAmount; }   public void setSgstAmount(double v) { this.sgstAmount = v; }
    public double getIgstAmount() { return igstAmount; }   public void setIgstAmount(double v) { this.igstAmount = v; }
    public double getUtgstAmount() { return utgstAmount; } public void setUtgstAmount(double v) { this.utgstAmount = v; }
    public double getGrandTotal() { return grandTotal; }   public void setGrandTotal(double v) { this.grandTotal = v; }
    public String getNotes() { return notes; }             public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status; }           public void setStatus(String status) { this.status = status; }
    public String getCancelReason() { return cancelReason; } public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
}