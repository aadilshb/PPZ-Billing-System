package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.ShopSettings;

import java.sql.*;

public class ShopSettingsDao {

    public ShopSettings get() {
        try (Connection c = Database.getInstance().getConnection();
        		PreparedStatement ps = c.prepareStatement(
        				  "SELECT shop_name,gstin,address,state_code,invoice_prefix,receipt_prefix,payment_prefix,bank_details,rounding_mode,backup_dir,auto_backup_enabled, " +
        				  "app_pin, pin_enabled, auto_lock_minutes, failed_pin_attempts " +
        				  "FROM settings_shop WHERE id=1"
        				);
             ResultSet rs = ps.executeQuery()) {
            ShopSettings s = new ShopSettings();
            if (rs.next()) {
                s.setShopName(nz(rs.getString(1), "My Shop"));
                s.setGstin(rs.getString(2));
                s.setAddress(nz(rs.getString(3), ""));
                s.setStateCode(nz(rs.getString(4), "32"));
                s.setInvoicePrefix(nz(rs.getString(5), "INV"));
                s.setReceiptPrefix(nz(rs.getString(6), "RCPT"));
                s.setPaymentPrefix(nz(rs.getString(7), "PMT"));
                s.setBankDetails(nz(rs.getString(8), ""));
                s.setRoundingMode(nz(rs.getString(9), "NEAREST"));
                s.setBackupDir(rs.getString(10));
                s.setAutoBackupEnabled(rs.getInt(11) != 0);
                s.setAppPin(rs.getString(12));
                s.setPinEnabled(rs.getInt(13) != 0);
                s.setAutoLockMinutes(rs.getInt(14));
                s.setFailedPinAttempts(rs.getInt(15));
            } else {
                s.setShopName("My Shop");
                s.setStateCode("32");
                s.setInvoicePrefix("INV");
                s.setReceiptPrefix("RCPT");
                s.setPaymentPrefix("PMT");
                s.setRoundingMode("NEAREST");
            }
            return s;
        } catch (SQLException e) {
            throw new RuntimeException("Load settings failed", e);
        }
    }

    public void save(ShopSettings s) {
        String sql = """
            UPDATE settings_shop
            SET shop_name = ?,
                gstin = ?,
                address = ?,
                state_code = ?,
                invoice_prefix = ?,
                receipt_prefix = ?,
                payment_prefix = ?,
                bank_details = ?,
                rounding_mode = ?,
                backup_dir = ?,
                auto_backup_enabled = ?,
                app_pin = ?,
                pin_enabled = ?,
                auto_lock_minutes = ?,
                failed_pin_attempts = ?
            WHERE id = 1
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getShopName());
            ps.setString(2, emptyToNull(s.getGstin()));
            ps.setString(3, emptyToNull(s.getAddress()));
            ps.setString(4, s.getStateCode());
            ps.setString(5, s.getInvoicePrefix());
            ps.setString(6, s.getReceiptPrefix());
            ps.setString(7, s.getPaymentPrefix());
            ps.setString(8, emptyToNull(s.getBankDetails()));
            ps.setString(9, s.getRoundingMode());
            ps.setString(10, emptyToNull(s.getBackupDir()));
            ps.setInt(11, s.isAutoBackupEnabled() ? 1 : 0);

            // app_pin: store plain text PIN, but NULL when empty
            String pin = s.getAppPin();
            if (pin == null || pin.isBlank()) ps.setNull(12, Types.VARCHAR);
            else ps.setString(12, pin);

            // pin_enabled: write 1/0
            ps.setInt(13, s.isPinEnabled() ? 1 : 0);

            // auto_lock_minutes: write integer (use -1 for Never)
            ps.setInt(14, s.getAutoLockMinutes());

            // failed_pin_attempts: integer
            ps.setInt(15, s.getFailedPinAttempts());

            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Save settings failed", e);
        }
    }

    private static String nz(String v, String def) { return v == null ? def : v; }
    private static String emptyToNull(String s) { return (s == null || s.isBlank()) ? null : s; }
}