package com.ppzpulse.ui;

import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import javafx.geometry.Insets;

public class PurchaseItemEditDialog {

    public static class Result {
        public final boolean confirmed;
        public final double qty;
        public final double unitCost;
        public final double gstRate;

        public Result(boolean confirmed, double qty, double unitCost, double gstRate) {
            this.confirmed = confirmed;
            this.qty = qty;
            this.unitCost = unitCost;
            this.gstRate = gstRate;
        }
    }

    public static Result showAndWait(Window owner, String productName, double qty, double unitCost, double gstRate) {
        Dialog<Result> dlg = new Dialog<>();
        dlg.initOwner(owner);
        dlg.setTitle("Edit Item - " + productName);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfQty  = new TextField(String.valueOf(qty));
        TextField tfCost = new TextField(String.valueOf(unitCost));
        TextField tfGst  = new TextField(String.valueOf(gstRate));
        Label lblLine    = new Label();

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Product"), new Label(productName));
        gp.addRow(1, new Label("Qty*"), tfQty);
        gp.addRow(2, new Label("Unit Cost*"), tfCost);
        gp.addRow(3, new Label("GST %*"), tfGst);
        gp.addRow(4, new Label("Line Total"), lblLine);
        dlg.getDialogPane().setContent(gp);

        // live compute
        Runnable recompute = () -> {
            try {
                double q = Double.parseDouble(tfQty.getText().trim());
                double c = Double.parseDouble(tfCost.getText().trim());
                double g = Double.parseDouble(tfGst.getText().trim());
                double taxable = q * c;
                double tax = taxable * g / 100.0;
                double line = Math.round((taxable + tax) * 100.0) / 100.0;
                lblLine.setText(String.format("%.2f", line));
            } catch (Exception ex) {
                lblLine.setText("-");
            }
        };

        tfQty.textProperty().addListener((o,ov,nv)->recompute.run());
        tfCost.textProperty().addListener((o,ov,nv)->recompute.run());
        tfGst.textProperty().addListener((o,ov,nv)->recompute.run());
        recompute.run();

        // validation before OK
        Button okBtn = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        okBtn.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            try {
                double q = Double.parseDouble(tfQty.getText().trim());
                double c = Double.parseDouble(tfCost.getText().trim());
                double g = Double.parseDouble(tfGst.getText().trim());
                if (q <= 0 || c < 0 || g < 0) throw new NumberFormatException();
                // valid
            } catch (NumberFormatException ex) {
                Alert a = new Alert(Alert.AlertType.INFORMATION, "Enter valid numbers: Qty (>0), Unit Cost (>=0), GST (>=0).", ButtonType.OK);
                a.initOwner(dlg.getOwner());
                a.showAndWait();
                ev.consume();
            }
        });

        dlg.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    double q = Double.parseDouble(tfQty.getText().trim());
                    double c = Double.parseDouble(tfCost.getText().trim());
                    double g = Double.parseDouble(tfGst.getText().trim());
                    return new Result(true, q, c, g);
                } catch (Exception ex) {
                    return null;
                }
            } else {
                return new Result(false, 0, 0, 0);
            }
        });

        return dlg.showAndWait().orElse(null);
    }
}