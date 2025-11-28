package com.ppzpulse.ui;

import com.ppzpulse.dao.SupplierDao;
import com.ppzpulse.model.Supplier;

import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.geometry.Insets;
import javafx.stage.Window;

public class AddSupplierDialog {

    public static Supplier show(Window owner) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Add Supplier");
        if (owner != null) dlg.initOwner(owner);

        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfName = new TextField();
        TextField tfGstin = new TextField();
        TextField tfPhone = new TextField();
        TextField tfAddress = new TextField();
        TextField tfState = new TextField();

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Name*"), tfName);
        gp.addRow(1, new Label("GSTIN"), tfGstin);
        gp.addRow(2, new Label("Phone"), tfPhone);
        gp.addRow(3, new Label("Address"), tfAddress);
        gp.addRow(4, new Label("State Code (2 digits)"), tfState);

        dlg.getDialogPane().setContent(gp);

        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            if (tfName.getText().trim().isEmpty()) {
                showAlert("Name is required");
                ev.consume();
            } else {
                String sc = tfState.getText().trim();
                if (!sc.isEmpty() && !sc.matches("\\d{2}")) {
                    showAlert("State code must be 2 digits or blank");
                    ev.consume();
                }
            }
        });

        Supplier created = null;
        if (dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            try {
                Supplier s = new Supplier();
                s.setName(tfName.getText().trim());
                s.setGstin(tfGstin.getText().trim().isEmpty() ? null : tfGstin.getText().trim());
                s.setPhone(tfPhone.getText().trim());
                s.setAddress(tfAddress.getText().trim());
                s.setStateCode(tfState.getText().trim());
                created = new SupplierDao().insert(s);
            } catch (Exception ex) {
                ex.printStackTrace();
                showAlert("Failed to add supplier: " + ex.getMessage());
            }
        }
        return created;
    }

    private static void showAlert(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait();
    }
}