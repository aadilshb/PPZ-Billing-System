package com.ppzpulse.ui;

import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.model.ShopSettings;
import com.ppzpulse.security.AppLockManager;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class SettingsController {

    @FXML private TextField tfName, tfGSTIN, tfState, tfPrefix, tfReceiptPrefix, tfPaymentPrefix;
    @FXML private TextArea taAddress, taBank;
    @FXML private ComboBox<String> cbRounding;
    @FXML private Button btnSave, btnReload;
    @FXML private TextField tfBackupDir;
    @FXML private Button btnBrowseBackup;
    @FXML private CheckBox chkAutoBackup;
    @FXML private Button btnBackupNow;

    // PIN UI
    @FXML private Label lblPinMasked;
    @FXML private Button btnSetPin, btnChangePin, btnDisablePin;
    @FXML private ComboBox<String> cbAutoLock;

    private final ShopSettingsDao dao = new ShopSettingsDao();
    private ShopSettings currentSettings;

    // mapping label->minutes
    private final LinkedHashMap<String,Integer> autoLockMap = new LinkedHashMap<>();

    @FXML
    private void initialize() {
        // rounding combo
        cbRounding.getItems().addAll("NEAREST","DOWN","UP");

        // auto-lock options
        autoLockMap.put("5 minutes", 5);
        autoLockMap.put("10 minutes", 10);
        autoLockMap.put("15 minutes", 15);
        autoLockMap.put("30 minutes", 30);
        autoLockMap.put("1 hour", 60);
        autoLockMap.put("2 hours", 120);
        autoLockMap.put("3 hours", 180);
        autoLockMap.put("4 hours", 240);
        autoLockMap.put("Never", -1);

        cbAutoLock.getItems().addAll(autoLockMap.keySet());

        // wire buttons
        btnReload.setOnAction(e -> load());
        btnSave.setOnAction(e -> save());
        btnBrowseBackup.setOnAction(e -> {
            javafx.stage.DirectoryChooser dc = new javafx.stage.DirectoryChooser();
            dc.setTitle("Choose Backup Folder");
            java.io.File chosen = dc.showDialog(tfBackupDir.getScene().getWindow());
            if (chosen != null) tfBackupDir.setText(chosen.getAbsolutePath());
        });
        btnBackupNow.setOnAction(e -> backupNow());

        btnSetPin.setOnAction(e -> handleSetPin());
        btnChangePin.setOnAction(e -> handleChangePin());
        btnDisablePin.setOnAction(e -> handleDisablePin());

        // initial load
        load();
    }

    private void load() {
        currentSettings = dao.get();

        tfName.setText(nz(currentSettings.getShopName()));
        tfGSTIN.setText(nz(currentSettings.getGstin()));
        taAddress.setText(nz(currentSettings.getAddress()));
        tfState.setText(nz(currentSettings.getStateCode()));
        tfPrefix.setText(nz(currentSettings.getInvoicePrefix()));
        tfReceiptPrefix.setText(nz(currentSettings.getReceiptPrefix()));
        tfPaymentPrefix.setText(nz(currentSettings.getPaymentPrefix()));
        taBank.setText(nz(currentSettings.getBankDetails()));
        cbRounding.getSelectionModel().select(nz(currentSettings.getRoundingMode(), "NEAREST"));
        tfBackupDir.setText(nz(currentSettings.getBackupDir()));
        chkAutoBackup.setSelected(currentSettings.isAutoBackupEnabled());

        // auto-lock selection - find label for minutes
        String labelForMinutes = autoLockMap.entrySet().stream()
                .filter(e -> e.getValue() == currentSettings.getAutoLockMinutes())
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse("15 minutes"); // default
        cbAutoLock.getSelectionModel().select(labelForMinutes);

        // PIN masked label
        updatePinMaskedLabel();
    }

    private void save() {
        String name = tfName.getText().trim();
        String state = tfState.getText().trim();
        String prefix = tfPrefix.getText().trim();
        String gstin  = tfGSTIN.getText().trim();

        if (name.isEmpty()) { info("Shop Name is required."); return; }
        if (!state.matches("\\d{2}")) { info("State Code must be 2 digits (e.g., 27)."); return; }
        if (!prefix.matches("[A-Za-z0-9_-]{1,10}")) { info("Invoice Prefix: 1-10 letters/digits/_/-"); return; }
        if (!gstin.isEmpty() && !gstin.matches("[A-Z0-9]{15}")) { info("GSTIN must be 15 uppercase alphanumeric."); return; }

        // Load the current (old) settings once for change detection
        ShopSettings old = currentSettings == null ? dao.get() : currentSettings;

        ShopSettings s = new ShopSettings();
        s.setShopName(name);
        s.setGstin(gstin.isEmpty()? null : gstin);
        s.setAddress(taAddress.getText().trim());
        s.setStateCode(state);
        s.setInvoicePrefix(prefix);
        s.setReceiptPrefix(tfReceiptPrefix.getText().trim().isEmpty() ? "RCPT" : tfReceiptPrefix.getText().trim());
        s.setPaymentPrefix(tfPaymentPrefix.getText().trim().isEmpty() ? "PMT" : tfPaymentPrefix.getText().trim());
        s.setBankDetails(taBank.getText().trim());
        s.setRoundingMode(cbRounding.getValue() == null ? "NEAREST" : cbRounding.getValue());
        s.setBackupDir(tfBackupDir.getText().trim().isEmpty() ? null : tfBackupDir.getText().trim());
        s.setAutoBackupEnabled(chkAutoBackup.isSelected());

        // Preserve PIN settings from currentSettings (unless user changed via pin buttons)
        s.setAppPin(currentSettings.getAppPin());
        s.setPinEnabled(currentSettings.isPinEnabled());
        s.setFailedPinAttempts(currentSettings.getFailedPinAttempts());

        // auto-lock from combo
        String sel = cbAutoLock.getSelectionModel().getSelectedItem();
        int minutes = autoLockMap.getOrDefault(sel, 15);
        s.setAutoLockMinutes(minutes);

        boolean invChanged  = !eq(nz(old.getInvoicePrefix()), nz(s.getInvoicePrefix()));
        boolean rcptChanged = !eq(nz(old.getReceiptPrefix()), nz(s.getReceiptPrefix()));
        boolean payChanged  = !eq(nz(old.getPaymentPrefix()), nz(s.getPaymentPrefix()));

        try {
            dao.save(s);
            currentSettings = dao.get(); // reload current settings after save
            
         // after reloading currentSettings
            AppLockManager alm = com.ppzpulse.security.AppLockManager.getInstance();
            // update inactivity setting in manager
            alm.setAutoLockMinutes(currentSettings.getAutoLockMinutes());
            // if PIN enabled/disabled changed externally, update manager as well
            if (currentSettings.isPinEnabled()) {
                alm.setPin(currentSettings.getAppPin());
                alm.setPinEnabled(true);
            } else {
                alm.setPinEnabled(false);
            }

            // Reset ONLY the counters whose prefixes changed
            if (invChanged || rcptChanged || payChanged) {
                try (java.sql.Connection c = com.ppzpulse.db.Database.getInstance().getConnection()) {
                    com.ppzpulse.dao.CounterDao counters = new com.ppzpulse.dao.CounterDao();
                    c.setAutoCommit(false);
                    try {
                        if (invChanged)  counters.reset(c, "sales_invoice");
                        if (rcptChanged) counters.reset(c, "receipt_voucher");
                        if (payChanged)  counters.reset(c, "payment_voucher");
                        c.commit();
                    } catch (Exception ex) {
                        c.rollback();
                        throw ex;
                    } finally {
                        c.setAutoCommit(true);
                    }
                }
            }

            updatePinMaskedLabel();

            StringBuilder sb = new StringBuilder("Saved.");
            if (invChanged || rcptChanged || payChanged) {
                sb.append("\nCounters reset for: ");
                boolean first = true;
                if (invChanged)  { sb.append("Invoice"); first = false; }
                if (rcptChanged) { if(!first) sb.append(", "); sb.append("Receipt"); first=false; }
                if (payChanged)  { if(!first) sb.append(", "); sb.append("Payment"); }
            }
            info(sb.toString());

        } catch (Exception ex) {
            ex.printStackTrace();
            info("Failed: " + ex.getMessage());
        }
    }

    private void updatePinMaskedLabel() {
        currentSettings = (currentSettings == null) ? dao.get() : currentSettings;
        boolean enabled = currentSettings.isPinEnabled();
        String pin = currentSettings.getAppPin();
        if (enabled && pin != null && !pin.isBlank()) {
            lblPinMasked.setText("****");
        } else {
            lblPinMasked.setText("Not set");
        }
    }

    // ---------------- PIN handlers ----------------

    private void handleSetPin() {
        // Ask for new PIN (twice)
        Optional<String[]> result = promptNewPinTwice("Set PIN", "Enter new PIN:", "Confirm new PIN:");
        if (result.isEmpty()) return;
        String newPin = result.get()[0];

        // Save to settings: set app_pin and enable
        try {
            ShopSettings s = dao.get();
            s.setAppPin(newPin);
            s.setPinEnabled(true);
            // reset failed attempts when setting new pin
            s.setFailedPinAttempts(0);
            dao.save(s);
            currentSettings = dao.get();
            updatePinMaskedLabel();
            
            com.ppzpulse.security.AppLockManager.getInstance().setPin(newPin);
            com.ppzpulse.security.AppLockManager.getInstance().setPinEnabled(true);
            
            info("PIN set and enabled.");
        } catch (Exception ex) {
            info("Failed to set PIN: " + ex.getMessage());
        }
    }

    private void handleChangePin() {
        // prompt current PIN
        String currentPin = promptForPin("Change PIN", "Enter current PIN:");
        if (currentPin == null) return; // cancelled

        ShopSettings s = dao.get();
        if (!s.isPinEnabled() || s.getAppPin() == null || !s.getAppPin().equals(currentPin)) {
            info("Current PIN is incorrect.");
            return;
        }

        Optional<String[]> result = promptNewPinTwice("Change PIN", "Enter new PIN:", "Confirm new PIN:");
        if (result.isEmpty()) return;
        String newPin = result.get()[0];

        try {
            s.setAppPin(newPin);
            s.setPinEnabled(true);
            s.setFailedPinAttempts(0);
            dao.save(s);
            currentSettings = dao.get();
            updatePinMaskedLabel();
            
            AppLockManager.getInstance().changePin(currentPin, newPin);
            
            info("PIN changed successfully.");
        } catch (Exception ex) {
            info("Failed to change PIN: " + ex.getMessage());
        }
    }

    private void handleDisablePin() {
        // require current PIN to disable
        String currentPin = promptForPin("Disable PIN", "Enter current PIN to disable:");
        if (currentPin == null) return;

        ShopSettings s = dao.get();
        if (!s.isPinEnabled() || s.getAppPin() == null || !s.getAppPin().equals(currentPin)) {
            info("Current PIN is incorrect.");
            return;
        }

        // Confirm
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Disable PIN protection? This will clear the stored PIN.", ButtonType.YES, ButtonType.NO);
        if (a.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

        try {
            s.setAppPin(null);
            s.setPinEnabled(false);
            s.setFailedPinAttempts(0);
            dao.save(s);
            
            com.ppzpulse.security.AppLockManager.getInstance().disablePin(currentPin);
            
            currentSettings = dao.get();
            updatePinMaskedLabel();
            info("PIN disabled and cleared.");
        } catch (Exception ex) {
            info("Failed to disable PIN: " + ex.getMessage());
        }
    }

    /**
     * Prompt a single PIN entry (modal dialog). Returns the PIN or null if cancelled.
     */
    private String promptForPin(String title, String message) {
        Dialog<String> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.setHeaderText(message);

        ButtonType ok = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        dlg.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);

        PasswordField pf = new PasswordField();
        pf.setPromptText("PIN");
        GridPane.setHgrow(pf, Priority.ALWAYS);

        grid.add(new Label("PIN:"), 0, 0);
        grid.add(pf, 1, 0);

        dlg.getDialogPane().setContent(grid);

        // Enable OK only when something entered
        Node okButton = dlg.getDialogPane().lookupButton(ok);
        okButton.setDisable(true);
        pf.textProperty().addListener((obs, o, n) -> okButton.setDisable(n == null || n.trim().isEmpty()));

        dlg.setResultConverter(bt -> {
            if (bt == ok) return pf.getText();
            return null;
        });

        return dlg.showAndWait().orElse(null);
    }

    /**
     * Prompt for new PIN twice. Returns Optional of {pin, confirm} or empty if cancelled.
     */
    private Optional<String[]> promptNewPinTwice(String title, String prompt1, String prompt2) {
        Dialog<String[]> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.setHeaderText(null);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);

        PasswordField pf1 = new PasswordField();
        pf1.setPromptText(prompt1);
        PasswordField pf2 = new PasswordField();
        pf2.setPromptText(prompt2);

        grid.add(new Label("New PIN:"), 0, 0);
        grid.add(pf1, 1, 0);
        grid.add(new Label("Confirm PIN:"), 0, 1);
        grid.add(pf2, 1, 1);

        GridPane.setHgrow(pf1, Priority.ALWAYS);
        GridPane.setHgrow(pf2, Priority.ALWAYS);

        dlg.getDialogPane().setContent(grid);

        Node okButton = dlg.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);

        // enable when both entries non-empty
        pf1.textProperty().addListener((obs, o, n) -> okButton.setDisable(pf1.getText().trim().isEmpty() || pf2.getText().trim().isEmpty()));
        pf2.textProperty().addListener((obs, o, n) -> okButton.setDisable(pf1.getText().trim().isEmpty() || pf2.getText().trim().isEmpty()));

        dlg.setResultConverter(bt -> {
            if (bt == ButtonType.OK) {
                return new String[] { pf1.getText(), pf2.getText() };
            }
            return null;
        });

        Optional<String[]> res = dlg.showAndWait();
        if (res.isEmpty()) return Optional.empty();

        String[] arr = res.get();
        if (!arr[0].equals(arr[1])) {
            info("PIN entries do not match.");
            return Optional.empty();
        }
        if (arr[0].trim().isEmpty()) {
            info("PIN cannot be empty.");
            return Optional.empty();
        }
        return Optional.of(new String[] { arr[0], arr[1] });
    }

    // ---------------- Backup (unchanged) ----------------
    private void backupNow() {
        String dir = tfBackupDir.getText() == null ? "" : tfBackupDir.getText().trim();
        if (dir.isEmpty()) { info("Please choose a Backup Location first."); return; }

        // Disallow nesting (backup folder inside PPZ_App_Data)
        Path dataDir = Paths.get(System.getProperty("user.home"), "PPZ_App_Data").toAbsolutePath().normalize();
        Path chosen  = Paths.get(dir).toAbsolutePath().normalize();
        if (chosen.startsWith(dataDir)) {
            info("Backup folder cannot be inside PPZ_App_Data. Please choose another location.");
            return;
        }

        btnBackupNow.setDisable(true);

        // Run off the UI thread
        Task<Path> task = new Task<>() {
            @Override protected Path call() {
                return new com.ppzpulse.service.BackupService().backupDailyTo(chosen);
            }
        };

        task.setOnSucceeded(ev -> {
            btnBackupNow.setDisable(false);
            Path out = task.getValue();
            info(out == null
                 ? "Backup skipped."
                 : "Backup created:\n" + out.toString());
        });

        task.setOnFailed(ev -> {
            btnBackupNow.setDisable(false);
            Throwable ex = task.getException();
            info("Backup failed: " + (ex == null ? "Unknown error" : ex.getMessage()));
        });

        new Thread(task, "BackupNowTask").start();
    }

    // ---------------- helpers ----------------

    private void info(String m) { new Alert(Alert.AlertType.INFORMATION, m, ButtonType.OK).showAndWait(); }
    private static String nz(String s) { return s == null ? "" : s; }
    private static String nz(String s, String def) { return s == null || s.isBlank() ? def : s; }
    private static boolean eq(String a, String b) { return a.trim().equalsIgnoreCase(b.trim()); }
}