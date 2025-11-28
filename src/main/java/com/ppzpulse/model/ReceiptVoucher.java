package com.ppzpulse.model;

import java.time.LocalDate;

public class ReceiptVoucher {
    private int id;
    private String voucherNo;
    private LocalDate date;
    private String customerName;
    private double amount;
    private String mode;
    private String notes;

    // getters and setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getVoucherNo() { return voucherNo; }
    public void setVoucherNo(String voucherNo) { this.voucherNo = voucherNo; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}