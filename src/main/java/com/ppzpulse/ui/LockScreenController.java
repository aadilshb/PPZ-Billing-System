package com.ppzpulse.ui;

import com.ppzpulse.security.AppLockManager;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

public class LockScreenController {

    @FXML private PasswordField pfPin;
    @FXML private Button btnUnlock, btnExit;
    @FXML private Label lblMsg;

    private AppLockManager manager;
    private Stage owner;

    public void setManager(AppLockManager m) { this.manager = m; }
    public void setOwner(Stage s) { this.owner = s; }

    @FXML
    private void initialize() {
        btnUnlock.setOnAction(e -> tryUnlock());
        btnExit.setOnAction(e -> {
            // force app exit
            System.exit(0);
        });
    }

    private void tryUnlock() {
        String pin = pfPin.getText() == null ? "" : pfPin.getText().trim();
        if (pin.isEmpty()) { lblMsg.setText("PIN is required."); return; }

        // if locked out overall
        if (manager.getFailedAttempts() >= 5) {
            lblMsg.setText("Too many failed attempts. Please restart the application to try again.");
            return;
        }

        boolean ok = manager.verifyPin(pin);
        if (ok) {
            // close dialog (modal)
            Stage st = (Stage) pfPin.getScene().getWindow();
            st.close();
        } else {
            int remaining = Math.max(0, 5 - manager.getFailedAttempts());
            lblMsg.setText("Incorrect PIN. Attempts left: " + remaining);
            pfPin.clear();
        }
    }
}