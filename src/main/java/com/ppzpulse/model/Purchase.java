package com.ppzpulse.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Purchase {
    private Integer id;
    private Integer supplierId;
    private String supplierStateCode; // snapshot
    private String invoiceNo;
    private LocalDate invoiceDate = LocalDate.now();
    private String gstMode;           // INTRA_SGST / INTRA_UTGST / INTER_IGST

    private double taxableAmount;
    private double cgstAmount, sgstAmount, igstAmount, utgstAmount;
    private double roundOff;
    private double grandTotal;
    private String notes;
    
    private String paymentStatus;
    
 // cancellation / status
    private String status = "ACTIVE";
    private String cancelReason;
    private java.time.LocalDate cancelledAt;

    private List<PurchaseItem> items = new ArrayList<>();

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getSupplierId() { return supplierId; }
    public void setSupplierId(Integer supplierId) { this.supplierId = supplierId; }
    public String getSupplierStateCode() { return supplierStateCode; }
    public void setSupplierStateCode(String supplierStateCode) { this.supplierStateCode = supplierStateCode; }
    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getGstMode() { return gstMode; }
    public void setGstMode(String gstMode) { this.gstMode = gstMode; }

    public double getTaxableAmount() { return taxableAmount; }
    public void setTaxableAmount(double taxableAmount) { this.taxableAmount = taxableAmount; }
    public double getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(double cgstAmount) { this.cgstAmount = cgstAmount; }
    public double getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(double sgstAmount) { this.sgstAmount = sgstAmount; }
    public double getIgstAmount() { return igstAmount; }
    public void setIgstAmount(double igstAmount) { this.igstAmount = igstAmount; }
    public double getUtgstAmount() { return utgstAmount; }
    public void setUtgstAmount(double utgstAmount) { this.utgstAmount = utgstAmount; }
    public double getRoundOff() { return roundOff; }
    public void setRoundOff(double roundOff) { this.roundOff = roundOff; }
    public double getGrandTotal() { return grandTotal; }
    public void setGrandTotal(double grandTotal) { this.grandTotal = grandTotal; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public List<PurchaseItem> getItems() { return items; }
    
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public java.time.LocalDate getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(java.time.LocalDate cancelledAt) { this.cancelledAt = cancelledAt; }
}
