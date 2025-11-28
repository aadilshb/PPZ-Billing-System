package com.ppzpulse.ui;

import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

public class SaleItemEditDialog {

    public static class Result {
        public final boolean confirmed;
        public final double qty;
        public final double unitPrice;
        public final double discount;
        public final double gstRate;

        public Result(boolean confirmed, double qty, double unitPrice, double discount, double gstRate) {
            this.confirmed = confirmed; this.qty = qty; this.unitPrice = unitPrice; this.discount = discount; this.gstRate = gstRate;
        }
    }

    public static Result showAndWait(Window owner, String productName, double qty, double unitPrice, double discount, double gstRate) {
        Dialog<Result> dlg = new Dialog<>();
        dlg.initOwner(owner);
        dlg.setTitle("Edit Item - " + productName);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfQty = new TextField(String.valueOf(qty));
        TextField tfPrice = new TextField(String.valueOf(unitPrice));
        TextField tfDisc = new TextField(String.valueOf(discount));
        TextField tfGst = new TextField(String.valueOf(gstRate));
        Label lblLine = new Label();

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8);
        gp.addRow(0, new Label("Product"), new Label(productName));
        gp.addRow(1, new Label("Qty*"), tfQty);
        gp.addRow(2, new Label("Unit Price*"), tfPrice);
        gp.addRow(3, new Label("Discount"), tfDisc);
        gp.addRow(4, new Label("GST %*"), tfGst);
        gp.addRow(5, new Label("Line Total"), lblLine);
        dlg.getDialogPane().setContent(gp);

        // live compute
        Runnable recompute = () -> {
            try {
                double q = Double.parseDouble(tfQty.getText().trim());
                double p = Double.parseDouble(tfPrice.getText().trim());
                double d = tfDisc.getText().trim().isEmpty() ? 0.0 : Double.parseDouble(tfDisc.getText().trim());
                double taxable = Math.max(0.0, q * p - d);
                double rate = Double.parseDouble(tfGst.getText().trim());
                double tax = taxable * rate / 100.0;
                lblLine.setText(String.format("%.2f", Math.round((taxable + tax) * 100.0) / 100.0));
            } catch (Exception ex) {
                lblLine.setText("-");
            }
        };

        tfQty.textProperty().addListener((o,ov,nv)->recompute.run());
        tfPrice.textProperty().addListener((o,ov,nv)->recompute.run());
        tfDisc.textProperty().addListener((o,ov,nv)->recompute.run());
        tfGst.textProperty().addListener((o,ov,nv)->recompute.run());
        recompute.run();

        // validation before OK
        Button okBtn = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        okBtn.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            try {
                double q = Double.parseDouble(tfQty.getText().trim());
                double p = Double.parseDouble(tfPrice.getText().trim());
                double d = tfDisc.getText().trim().isEmpty() ? 0.0 : Double.parseDouble(tfDisc.getText().trim());
                double g = Double.parseDouble(tfGst.getText().trim());
                if (q <= 0 || p < 0 || d < 0 || g < 0) throw new NumberFormatException();
                // pass: close dialog normally
            } catch (NumberFormatException ex) {
                Alert a = new Alert(Alert.AlertType.INFORMATION, "Enter valid numbers for Qty (>0), Price, Discount and GST.", ButtonType.OK);
                a.initOwner(dlg.getOwner());
                a.showAndWait();
                ev.consume();
            }
        });

        dlg.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    double q = Double.parseDouble(tfQty.getText().trim());
                    double p = Double.parseDouble(tfPrice.getText().trim());
                    double d = tfDisc.getText().trim().isEmpty() ? 0.0 : Double.parseDouble(tfDisc.getText().trim());
                    double g = Double.parseDouble(tfGst.getText().trim());
                    return new Result(true, q, p, d, g);
                } catch (Exception ex) {
                    return null;
                }
            } else {
                return new Result(false, 0,0,0,0);
            }
        });

        return dlg.showAndWait().orElse(null);
    }
}