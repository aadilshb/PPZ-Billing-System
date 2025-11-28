package com.ppzpulse.model;

public class Supplier {
    private Integer id;
    private String name;
    private String gstin;       // 15 chars (optional but recommended)
    private String phone;
    private String address;
    private String stateCode;   // 2-digit GST state code (e.g., "27")
    private boolean active = true;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    
    @Override
    public String toString() {
        return name == null ? "" : name;
    }
    
}
