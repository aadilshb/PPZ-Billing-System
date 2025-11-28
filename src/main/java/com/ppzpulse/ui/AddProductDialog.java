package com.ppzpulse.ui;

import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.model.Product;

import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.geometry.Insets;
import javafx.stage.Window;

public class AddProductDialog {

    public static Product show(Window owner) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Add Product");
        if (owner != null) dlg.initOwner(owner);

        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfName = new TextField();
        TextField tfHsn = new TextField();
        TextField tfUnit = new TextField();
        TextField tfSale = new TextField("0");
        TextField tfPurchase = new TextField("0");
        TextField tfGst = new TextField("0");
        TextField tfMinStock = new TextField("0");

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Name*"), tfName);
        gp.addRow(1, new Label("HSN"), tfHsn);
        gp.addRow(2, new Label("Unit"), tfUnit);
        gp.addRow(3, new Label("Sale Price"), tfSale);
        gp.addRow(4, new Label("Purchase Price"), tfPurchase);
        gp.addRow(5, new Label("GST %"), tfGst);
        gp.addRow(6, new Label("Min Stock"), tfMinStock);

        dlg.getDialogPane().setContent(gp);

        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            if (tfName.getText().trim().isEmpty()) {
                showAlert("Name is required");
                ev.consume();
                return;
            }
            try {
                Double.parseDouble(tfSale.getText().trim());
                Double.parseDouble(tfPurchase.getText().trim());
                Double.parseDouble(tfGst.getText().trim());
                Double.parseDouble(tfMinStock.getText().trim());
            } catch (NumberFormatException nfe) {
                showAlert("Price/GST/MinStock must be numbers");
                ev.consume();
            }
        });

        Product created = null;
        if (dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            try {
                Product p = new Product();
                p.setName(tfName.getText().trim());
                p.setHsnCode(tfHsn.getText().trim());
                p.setUnit(tfUnit.getText().trim());
                p.setSalePrice(Double.parseDouble(tfSale.getText().trim()));
                p.setPurchasePrice(Double.parseDouble(tfPurchase.getText().trim()));
                p.setGstRate(Double.parseDouble(tfGst.getText().trim()));
                p.setMinStock(Double.parseDouble(tfMinStock.getText().trim()));
                // default stock = 0
                p.setStockQty(0);
                created = new ProductDao().insert(p);
            } catch (Exception ex) {
                ex.printStackTrace();
                showAlert("Failed to add product: " + ex.getMessage());
            }
        }
        return created;
    }

    private static void showAlert(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait();
    }
}