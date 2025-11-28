package com.ppzpulse.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Sale {
    private Integer id;
    private Integer customerId;               // null for cash sales
    private String invoiceNo;
    private LocalDate invoiceDate = LocalDate.now();
    private String paymentMode;
    private String paymentStatus;
 // cancellation / status
    private String status = "ACTIVE";      // ACTIVE / CANCELLED
    private String cancelReason;
    private java.time.LocalDate cancelledAt;

    // snapshot/billing
    private String billingName;
    private String billingAddress;
    private String billingGstin;
    private String billingStateCode;
    private String billingPhone;

    private String gstMode;                   // INTRA_SGST / INTRA_UTGST / INTER_IGST
    private double taxableAmount, cgstAmount, sgstAmount, igstAmount, utgstAmount, roundOff, grandTotal;

    private String shiptoName;
    private String shiptoAddress;
    private String shiptoStateCode;
    private String shiptoPhone;
    
    private final List<SaleItem> items = new ArrayList<>();

    // getters/setters ...
    public Integer getId() { return id; } public void setId(Integer id) { this.id = id; }
    public Integer getCustomerId() { return customerId; } public void setCustomerId(Integer customerId) { this.customerId = customerId; }
    public String getInvoiceNo() { return invoiceNo; } public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDate getInvoiceDate() { return invoiceDate; } public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getPaymentMode() { return paymentMode; } public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public String getBillingName() { return billingName; } public void setBillingName(String billingName) { this.billingName = billingName; }
    public String getBillingAddress() { return billingAddress; } public void setBillingAddress(String billingAddress) { this.billingAddress = billingAddress; }
    public String getBillingPhone() { return billingPhone; }
    public void setBillingPhone(String billingPhone) { this.billingPhone = billingPhone; }
    public String getBillingGstin() { return billingGstin; } public void setBillingGstin(String billingGstin) { this.billingGstin = billingGstin; }
    public String getBillingStateCode() { return billingStateCode; } public void setBillingStateCode(String billingStateCode) { this.billingStateCode = billingStateCode; }
    public String getGstMode() { return gstMode; } public void setGstMode(String gstMode) { this.gstMode = gstMode; }
    public double getTaxableAmount() { return taxableAmount; } public void setTaxableAmount(double taxableAmount) { this.taxableAmount = taxableAmount; }
    public double getCgstAmount() { return cgstAmount; } public void setCgstAmount(double cgstAmount) { this.cgstAmount = cgstAmount; }
    public double getSgstAmount() { return sgstAmount; } public void setSgstAmount(double sgstAmount) { this.sgstAmount = sgstAmount; }
    public double getIgstAmount() { return igstAmount; } public void setIgstAmount(double igstAmount) { this.igstAmount = igstAmount; }
    public double getUtgstAmount() { return utgstAmount; } public void setUtgstAmount(double utgstAmount) { this.utgstAmount = utgstAmount; }
    public double getRoundOff() { return roundOff; } public void setRoundOff(double roundOff) { this.roundOff = roundOff; }
    public double getGrandTotal() { return grandTotal; } public void setGrandTotal(double grandTotal) { this.grandTotal = grandTotal; }
    public List<SaleItem> getItems() { return items; }
    
    public String getShiptoName() { return shiptoName; }
    public void setShiptoName(String shiptoName) { this.shiptoName = shiptoName; }
    public String getShiptoAddress() { return shiptoAddress; }
    public void setShiptoAddress(String shiptoAddress) { this.shiptoAddress = shiptoAddress; }
    public String getShiptoStateCode() { return shiptoStateCode; }
    public void setShiptoStateCode(String shiptoStateCode) { this.shiptoStateCode = shiptoStateCode; }
    
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    

	// getters/setters for cancellation
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	
	public String getCancelReason() { return cancelReason; }
	public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
	
	public java.time.LocalDate getCancelledAt() { return cancelledAt; }
	public void setCancelledAt(java.time.LocalDate cancelledAt) { this.cancelledAt = cancelledAt; }
	
    // new: invoice date-time (actual time of sale)
    private LocalDateTime invoiceTime;

    public LocalDateTime getInvoiceTime() { return invoiceTime; }
    public void setInvoiceTime(LocalDateTime invoiceTime) { this.invoiceTime = invoiceTime; }

    // convenience formatted (yyyy-MM-dd HH:mm)
    public String getInvoiceTimeFormatted() {
        if (invoiceTime == null) return "";
        return invoiceTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }
    
    
    public String getShiptoPhone() { return shiptoPhone; }
    public void setShiptoPhone(String v) { this.shiptoPhone = v; }
}
