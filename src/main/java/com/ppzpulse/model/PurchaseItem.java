package com.ppzpulse.model;

public class PurchaseItem {
    private Integer id;
    private Integer purchaseId;
    private Integer productId;
    private String description;
    private String hsnCode;
    private double qty;
    private double unitCost;
    private double discountAmount; // optional
    private double gstRate;        // total %

    // computed/snapshotted
    private double taxableValue;
    private double cgstRate, sgstRate, igstRate, utgstRate;
    private double cgstAmount, sgstAmount, igstAmount, utgstAmount;
    private double lineTotal;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getPurchaseId() { return purchaseId; }
    public void setPurchaseId(Integer purchaseId) { this.purchaseId = purchaseId; }
    public Integer getProductId() { return productId; }
    public void setProductId(Integer productId) { this.productId = productId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHsnCode() { return hsnCode; }
    public void setHsnCode(String hsnCode) { this.hsnCode = hsnCode; }
    public double getQty() { return qty; }
    public void setQty(double qty) { this.qty = qty; }
    public double getUnitCost() { return unitCost; }
    public void setUnitCost(double unitCost) { this.unitCost = unitCost; }
    public double getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(double discountAmount) { this.discountAmount = discountAmount; }
    public double getGstRate() { return gstRate; }
    public void setGstRate(double gstRate) { this.gstRate = gstRate; }

    public double getTaxableValue() { return taxableValue; }
    public void setTaxableValue(double taxableValue) { this.taxableValue = taxableValue; }
    public double getCgstRate() { return cgstRate; }
    public void setCgstRate(double cgstRate) { this.cgstRate = cgstRate; }
    public double getSgstRate() { return sgstRate; }
    public void setSgstRate(double sgstRate) { this.sgstRate = sgstRate; }
    public double getIgstRate() { return igstRate; }
    public void setIgstRate(double igstRate) { this.igstRate = igstRate; }
    public double getUtgstRate() { return utgstRate; }
    public void setUtgstRate(double utgstRate) { this.utgstRate = utgstRate; }
    public double getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(double cgstAmount) { this.cgstAmount = cgstAmount; }
    public double getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(double sgstAmount) { this.sgstAmount = sgstAmount; }
    public double getIgstAmount() { return igstAmount; }
    public void setIgstAmount(double igstAmount) { this.igstAmount = igstAmount; }
    public double getUtgstAmount() { return utgstAmount; }
    public void setUtgstAmount(double utgstAmount) { this.utgstAmount = utgstAmount; }
    public double getLineTotal() { return lineTotal; }
    public void setLineTotal(double lineTotal) { this.lineTotal = lineTotal; }
}
