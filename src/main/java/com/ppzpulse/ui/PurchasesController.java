package com.ppzpulse.ui;

import com.ppzpulse.dao.SupplierDao;
import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.dao.ShopSettingsDao;
import com.ppzpulse.model.Supplier;
import com.ppzpulse.model.Product;
import com.ppzpulse.model.Purchase;
import com.ppzpulse.model.PurchaseItem;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import com.ppzpulse.service.PurchaseService;
import com.ppzpulse.service.SalesService;

import javafx.beans.property.*;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.geometry.Insets;
import javafx.scene.Node;

import java.time.LocalDate;
import java.util.List;

public class PurchasesController {

    // FXML
    @FXML private ComboBox<Supplier> cbSupplier; // hidden
    @FXML private Button btnChooseSupplier;
    @FXML private Label lblChosenSupplier;

    @FXML private TextField tfInvoiceNo, tfNotes;
    @FXML private DatePicker dpDate;

    @FXML private TableView<PurchaseItemVM> tableItems;
    @FXML private TableColumn<PurchaseItemVM, String> colProduct, colHSN;
    @FXML private TableColumn<PurchaseItemVM, Number> colQty, colCost, colGST, colTaxable, colTax, colLine;

    @FXML private Button btnAddItem, btnRemoveItem, btnSave;
    @FXML private Button btnEditItem;

    @FXML private ComboBox<String> cbPayStatus;

    @FXML private Label lblTaxable, lblCGST, lblSGSTUT, lblIGST, lblGrand;

    private final SupplierDao supplierDao = new SupplierDao();
    private final ProductDao productDao = new ProductDao();
    private final PurchaseService purchaseService = new PurchaseService();

    private final ObservableList<PurchaseItemVM> items = FXCollections.observableArrayList();

    // GST mode: INTER_IGST / INTRA_SGST / INTRA_UTGST
    private String gstMode = "INTER_IGST";
    
    @FXML private Label lblCaptionCGST;
    @FXML private Label lblCaptionSGSTUT;
    @FXML private Label lblCaptionIGST;

    @FXML
    private void initialize() {
        // 🔍 choose supplier
        btnChooseSupplier.setOnAction(e -> {
            List<Supplier> suppliers = supplierDao.findAll();
            @SuppressWarnings("unchecked")
            Supplier chosen = SearchDialog.show(
            	    "Select Supplier",
            	    suppliers,
            	    () -> AddSupplierDialog.show(cbSupplier.getScene().getWindow()),
            	    new SearchColumn<>("Name", Supplier::getName),
            	    new SearchColumn<>("GSTIN", Supplier::getGstin),
            	    new SearchColumn<>("Phone", Supplier::getPhone),
            	    new SearchColumn<>("State", Supplier::getStateCode)
            	);
            if (chosen != null) {
                cbSupplier.setValue(chosen); // keep backing combo updated
                lblChosenSupplier.setText(chosen.getName());
                // recompute GST mode based on supplier state and refresh totals
                recomputeMode();
                refreshTotals();
            }
        });

        // also react when programmatic selection happens
        cbSupplier.valueProperty().addListener((o, oldVal, newVal) -> {
            if (newVal != null) {
                lblChosenSupplier.setText(newVal.getName());
                recomputeMode();
                refreshTotals();
            } else {
                lblChosenSupplier.setText("");
                recomputeMode();
                refreshTotals();
            }
        });

        dpDate.setValue(LocalDate.now());

        cbPayStatus.setItems(FXCollections.observableArrayList("PAID", "CREDIT"));
        cbPayStatus.getSelectionModel().select("PAID");

        // table bindings
        tableItems.setItems(items);
        colProduct.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().productName.get()));
        colHSN.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().hsn.get()));
        colQty.setCellValueFactory(c -> c.getValue().qty);
        colCost.setCellValueFactory(c -> c.getValue().unitCost);
        colGST.setCellValueFactory(c -> c.getValue().gstRate);
        colTaxable.setCellValueFactory(c -> c.getValue().taxableValue);
        colTax.setCellValueFactory(c -> new SimpleDoubleProperty(
            round2(c.getValue().cgstAmount.get() + c.getValue().sgstAmount.get()
                    + c.getValue().igstAmount.get() + c.getValue().utgstAmount.get())
        ));
        colLine.setCellValueFactory(c -> c.getValue().lineTotal);

        btnAddItem.setOnAction(e -> onAddItem());
        btnRemoveItem.setOnAction(e -> onRemoveItem());
        btnEditItem.setOnAction(e -> onEditSelectedItem());

	     // double-click to edit row
	     tableItems.setRowFactory(tv -> {
	         TableRow<PurchaseItemVM> row = new TableRow<>();
	         row.setOnMouseClicked(evt -> {
	             if (evt.getClickCount() == 2 && !row.isEmpty()) {
	                 onEditSelectedItem();
	             }
	         });
	         return row;
	     });
        btnSave.setOnAction(e -> onSave());

        refreshTotals();
    }


    @SuppressWarnings("unchecked")
    private void onAddItem() {
        List<Product> products = productDao.findAll();
        if (products.isEmpty()) { info("Add products first."); return; }

        // Use new search dialog
        Product p = SearchDialog.show(
        	    "Select Product",
        	    products,
        	    () -> AddProductDialog.show(tableItems.getScene().getWindow()),
        	    new SearchColumn<>("Name", Product::getName),
        	    new SearchColumn<>("HSN", Product::getHsnCode),
        	    new SearchColumn<>("Unit", Product::getUnit)
        	);

        if (p == null) return; // user cancelled

        // Dialog for qty, cost, gst
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Add Purchase Item");
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfQty  = new TextField();
        TextField tfCost = new TextField(String.valueOf(p.getPurchasePrice()));
        TextField tfGst  = new TextField(String.valueOf(p.getGstRate()));

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Product"), new Label(p.getName()));
        gp.addRow(1, new Label("Qty*"), tfQty);
        gp.addRow(2, new Label("Unit Cost*"), tfCost);
        gp.addRow(3, new Label("GST %*"), tfGst);

        dlg.getDialogPane().setContent(gp);

        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            try {
                double qty  = Double.parseDouble(tfQty.getText().trim());
                double cost = Double.parseDouble(tfCost.getText().trim());
                double gst  = Double.parseDouble(tfGst.getText().trim());
                if (qty <= 0 || cost < 0 || gst < 0) throw new NumberFormatException();

                PurchaseItemVM vm = new PurchaseItemVM();
                vm.productId = p.getId();
                vm.productName.set(p.getName());
                vm.hsn.set(nz(p.getHsnCode()));
                vm.qty.set(qty);
                vm.unitCost.set(cost);
                vm.gstRate.set(gst);
                recalcLine(vm);
                items.add(vm);
                refreshTotals();
            } catch (NumberFormatException ex) {
                info("Enter valid positive numbers for Qty/Cost/GST.");
                ev.consume();
            }
        });

        dlg.showAndWait();
    }


    private void onRemoveItem() {
        PurchaseItemVM sel = tableItems.getSelectionModel().getSelectedItem();
        if (sel != null) {
            items.remove(sel);
            refreshTotals();
        }
    }

	private void onSave() {
	    Supplier sup = cbSupplier.getValue();
	    if (sup == null) { info("Select a supplier."); return; }
	    if (items.isEmpty()) { info("Add at least one item."); return; }
	
	    if (tfInvoiceNo.getText().trim().isEmpty()) {
	        info("Invoice No is required.");
	        return;
	    }
	
	    Purchase p = new Purchase();
	    p.setSupplierId(sup.getId());
	    p.setSupplierStateCode(nz(sup.getStateCode()));
	    p.setInvoiceNo(nz(tfInvoiceNo.getText()));
	    p.setInvoiceDate(dpDate.getValue());
	    p.setPaymentStatus(cbPayStatus.getValue());
	    p.setNotes(nz(tfNotes.getText()));
	
	    for (PurchaseItemVM vm : items) {
	        PurchaseItem it = new PurchaseItem();
	        it.setProductId(vm.productId);
	        it.setDescription(vm.productName.get());
	        it.setHsnCode(vm.hsn.get());
	        it.setQty(vm.qty.get());
	        it.setUnitCost(vm.unitCost.get());
	        it.setGstRate(vm.gstRate.get());
	        // discount left 0 for now
	        p.getItems().add(it);
	    }
	
	    try {
	        purchaseService.savePurchase(p);
	        info("Purchase saved. Stock updated.");
	
	        // reset form first - user stays on page if Cancel
	        cbSupplier.setValue(null);
	        cbSupplier.getSelectionModel().clearSelection();
	        lblChosenSupplier.setText("");
	        tfInvoiceNo.clear();
	        tfNotes.clear();
	        items.clear();
	        refreshTotals();
	
	        // Show redirect dialog (10s)
	        Node ownerNode = tableItems;
	        RedirectDialog.show(ownerNode, 10, "Redirecting", "Redirecting to Dashboard",
	            // onOk -> load dashboard
	            () -> {
	                try {
	                    javafx.scene.Node node = javafx.fxml.FXMLLoader.load(getClass().getResource("/ui/DashboardView.fxml"));
	                    javafx.scene.layout.StackPane content = (javafx.scene.layout.StackPane) tableItems.getScene().lookup("#contentArea");
	                    if (content != null) {
	                        content.getChildren().setAll(node);
	                    }
	                } catch (Exception ex) {
	                    ex.printStackTrace();
	                    javafx.application.Platform.runLater(() -> info("Failed to open Dashboard: " + ex.getMessage()));
	                }
	            },
	            // onCancel -> remain on Purchase page; optionally reinitialize
	            () -> {
	                javafx.application.Platform.runLater(() -> {
	                    dpDate.setValue(LocalDate.now());
	                    cbPayStatus.getSelectionModel().select("PAID");
	                });
	            }
	        );
	
	    } catch (Exception ex) {
	        ex.printStackTrace();
	        info("Failed: " + ex.getMessage());
	    }
	}

    /**
     * Recalculate one line using current gstMode.
     */
    private void recalcLine(PurchaseItemVM vm) {
        double taxable = vm.qty.get() * vm.unitCost.get();
        double gst = vm.gstRate.get();

        vm.taxableValue.set(round2(taxable));
        // reset
        vm.cgstAmount.set(0);
        vm.sgstAmount.set(0);
        vm.utgstAmount.set(0);
        vm.igstAmount.set(0);

        double totalTax = round2(taxable * gst / 100.0);

        if ("INTER_IGST".equals(gstMode)) {
            vm.igstAmount.set(totalTax);
        } else if ("INTRA_UTGST".equals(gstMode)) {
            double half = round2(totalTax / 2.0);
            vm.cgstAmount.set(half);
            vm.utgstAmount.set(round2(totalTax - half)); // adjust to avoid rounding gap
        } else {
            // INTRA_SGST (default)
            double half = round2(totalTax / 2.0);
            vm.cgstAmount.set(half);
            vm.sgstAmount.set(round2(totalTax - half));
        }

        vm.lineTotal.set(round2(taxable + vm.cgstAmount.get() + vm.sgstAmount.get() + vm.utgstAmount.get() + vm.igstAmount.get()));
    }


    /**
     * Refresh totals shown in the UI (taxable, CGST, SGST/UTGST, IGST, grand)
     */
    private void refreshTotals() {
        // Ensure all lines are recalculated with current mode
        items.forEach(this::recalcLine);

        double taxable = items.stream().mapToDouble(i -> i.taxableValue.get()).sum();
        double cgst = items.stream().mapToDouble(i -> i.cgstAmount.get()).sum();
        double sgstut = items.stream().mapToDouble(i -> i.sgstAmount.get() + i.utgstAmount.get()).sum();
        double igst = items.stream().mapToDouble(i -> i.igstAmount.get()).sum();
        double grand = taxable + cgst + sgstut + igst;

        lblTaxable.setText(fmt(taxable));
        lblCGST.setText(fmt(cgst));
        lblSGSTUT.setText(fmt(sgstut));
        lblIGST.setText(fmt(igst));
        lblGrand.setText(fmt(grand));

        // show only IGST row when IGST > 0, otherwise show CGST + SGST/UTGST
        double EPS = 1e-9;
        boolean hasIgst = Math.abs(igst) > EPS;

        // toggle CGST caption & value
        lblCaptionCGST.setVisible(!hasIgst);
        lblCaptionCGST.setManaged(!hasIgst);
        lblCGST.setVisible(!hasIgst);
        lblCGST.setManaged(!hasIgst);

        // toggle SGST/UTGST caption & value
        lblCaptionSGSTUT.setVisible(!hasIgst);
        lblCaptionSGSTUT.setManaged(!hasIgst);
        lblSGSTUT.setVisible(!hasIgst);
        lblSGSTUT.setManaged(!hasIgst);

        // toggle IGST caption & value
        lblCaptionIGST.setVisible(hasIgst);
        lblCaptionIGST.setManaged(hasIgst);
        lblIGST.setVisible(hasIgst);
        lblIGST.setManaged(hasIgst);
    }

    /**
     * Determine gstMode based on shop state vs supplier state.
     */
    private void recomputeMode() {
        String supState = "";
        Supplier sup = cbSupplier.getValue();
        if (sup != null) supState = nz(sup.getStateCode());

        if (supState == null || supState.isBlank() || supState.length() != 2) {
            // fallback to INTER (assume interstate if unknown)
            gstMode = "INTER_IGST";
            return;
        }

        String shopState = "27";
        try {
            shopState = new ShopSettingsDao().get().getStateCode().trim();
        } catch (Exception e) {
            shopState = "27";
        }

        if (shopState.equals(supState)) {
            gstMode = SalesService.UT_NO_LEGISLATURE.contains(shopState) ? "INTRA_UTGST" : "INTRA_SGST";
        } else {
            gstMode = "INTER_IGST";
        }
    }


    private static String fmt(double v) { return String.format("%.2f", v); }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static void info(String m) { new Alert(Alert.AlertType.INFORMATION, m, ButtonType.OK).showAndWait(); }
    private static String nz(String s) { return s == null ? "" : s.trim(); }

    // ViewModel for Table rows
    public static class PurchaseItemVM {
        int productId;
        final SimpleStringProperty productName = new SimpleStringProperty("");
        final SimpleStringProperty hsn = new SimpleStringProperty("");
        final SimpleDoubleProperty qty = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty unitCost = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty gstRate = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty taxableValue = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty cgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty sgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty igstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty utgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty lineTotal = new SimpleDoubleProperty(0);
    }
    
    private void onEditSelectedItem() {
        PurchaseItemVM sel = tableItems.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select an item to edit."); return; }

        // Show modal edit dialog (UI-only change)
        PurchaseItemEditDialog.Result res = PurchaseItemEditDialog.showAndWait(
            tableItems.getScene().getWindow(),
            sel.productName.get(),
            sel.qty.get(),
            sel.unitCost.get(),
            sel.gstRate.get()
        );

        if (res != null && res.confirmed) {
            // apply changes in-place
            sel.qty.set(res.qty);
            sel.unitCost.set(res.unitCost);
            sel.gstRate.set(res.gstRate);
            // recalc this line and totals
            recalcLine(sel);
            refreshTotals();
        }
    }
}