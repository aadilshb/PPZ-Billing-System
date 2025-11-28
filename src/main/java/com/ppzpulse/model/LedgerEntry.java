package com.ppzpulse.model;

import java.time.LocalDate;

public class LedgerEntry {
    private int id;            // DB row id (for receipts/payments)
    private LocalDate date;
    private String type;       // Opening / Invoice / Receipt / Purchase / Payment
    private String ref;        // invoice no or voucher number
    private double debit;      // money we receive (or reduces payable)
    private double credit;     // money we owe (or increases payable)
    private double running;    // running balance per tab logic
    private String extra;      // 🔹 new: extra info (e.g., pdf_path)

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getRef() { return ref; }
    public void setRef(String ref) { this.ref = ref; }

    public double getDebit() { return debit; }
    public void setDebit(double debit) { this.debit = debit; }

    public double getCredit() { return credit; }
    public void setCredit(double credit) { this.credit = credit; }

    public double getRunning() { return running; }
    public void setRunning(double running) { this.running = running; }

    // --- new extra field ---
    public String getExtra() { return extra; }
    public void setExtra(String extra) { this.extra = extra; }
}