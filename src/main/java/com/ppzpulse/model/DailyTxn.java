package com.ppzpulse.model;

import java.time.LocalDate;

public class DailyTxn {
    private LocalDate date;
    private String type;      // SALE / PURCHASE / RECEIPT / PAYMENT
    private String party;     // customer/supplier name (or Cash Customer)
    private String ref;       // invoice no / note
    private double debit;     // money in (receipts, payments to us) – for consistency we define:
    private double credit;    // money out (payments we make)
    private double amount;    // raw amount (grand_total for sale/purchase; amount for receipt/payment)

    public LocalDate getDate() { return date; } public void setDate(LocalDate date) { this.date = date; }
    public String getType() { return type; } public void setType(String type) { this.type = type; }
    public String getParty() { return party; } public void setParty(String party) { this.party = party; }
    public String getRef() { return ref; } public void setRef(String ref) { this.ref = ref; }
    public double getDebit() { return debit; } public void setDebit(double debit) { this.debit = debit; }
    public double getCredit() { return credit; } public void setCredit(double credit) { this.credit = credit; }
    public double getAmount() { return amount; } public void setAmount(double amount) { this.amount = amount; }
}
