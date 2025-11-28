package com.ppzpulse.ui;

import com.ppzpulse.dao.CustomerDao;
import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.model.Customer;
import com.ppzpulse.model.Product;
import com.ppzpulse.model.Sale;
import com.ppzpulse.model.SaleItem;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import com.ppzpulse.service.SalesService;

import javafx.beans.property.*;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.Node;

import java.time.LocalDate;
import java.util.List;

public class SalesController {

    // FXML bindings
    @FXML private ComboBox<Customer> cbCustomer; // hidden backing box
    @FXML private Button btnChooseCustomer;
    @FXML private Label lblChosenCustomer;

    @FXML private TextField tfInvoiceNo, tfAddress, tfGSTIN, tfStateCode;
    @FXML private DatePicker dpDate;

    @FXML private TableView<SaleItemVM> tableItems;
    @FXML private TableColumn<SaleItemVM, String> colProduct, colHSN;
    @FXML private TableColumn<SaleItemVM, Number> colQty, colPrice, colDisc, colGST, colTaxable, colCGST, colSGST, colIGST, colLine;

    @FXML private Button btnAddItem, btnRemoveItem, btnSave;
    @FXML private Button btnEditItem;

    @FXML private Label lblTaxable, lblCGST, lblSGSTUT, lblIGST, lblGrand;
    
    @FXML private ComboBox<String> cbPayStatus;
    @FXML private ComboBox<String> cbPayMode;
    
    @FXML private TextField tfPhone;
    
    @FXML private TextField tfShipPhone;
    
    @FXML private Label lblCaptionCGST;
    @FXML private Label lblCaptionSGSTUT;
    @FXML private Label lblCaptionIGST;
    
    @FXML private TextField tfShipName, tfShipAddress, tfShipState;
    @FXML private CheckBox chkSameAsBill;

    private final CustomerDao customerDao = new CustomerDao();
    private final ProductDao productDao = new ProductDao();
    private final SalesService salesService = new SalesService();

    private final ObservableList<SaleItemVM> items = FXCollections.observableArrayList();

    private String gstMode = "INTER_IGST"; // recalculated when customer/state chosen

    @FXML
    private void initialize() {
        // 🔍 choose customer
        btnChooseCustomer.setOnAction(e -> {
            List<Customer> list = customerDao.findAll();
            @SuppressWarnings("unchecked")
            Customer chosen = SearchDialog.show(
            	    "Select Customer",
            	    list,
            	    () -> AddCustomerDialog.show(cbCustomer.getScene().getWindow()), // add-callback
            	    new SearchColumn<>("Name", Customer::getName),
            	    new SearchColumn<>("GSTIN", Customer::getGstin),
            	    new SearchColumn<>("Phone", Customer::getPhone),
            	    new SearchColumn<>("State", Customer::getStateCode)
            	);
            if (chosen != null) {
                cbCustomer.setValue(chosen); // keep backing combo updated
                lblChosenCustomer.setText(chosen.getName());
                tfAddress.setText(nz(chosen.getAddress()));
                tfGSTIN.setText(nz(chosen.getGstin()));
                tfStateCode.setText(nz(chosen.getStateCode()));
                // NEW: populate phone field (editable by user)
                tfPhone.setText(nz(chosen.getPhone()));
                if (chkSameAsBill.isSelected()) {
                    tfShipPhone.setText(nz(chosen.getPhone()));
                }
                if (chkSameAsBill.isSelected()) copyBillToShip();
                recomputeMode();
                recalcAll();
            }
        });

        // still listen for programmatic changes
        cbCustomer.valueProperty().addListener((o, old, sel) -> {
            if (sel != null) {
                lblChosenCustomer.setText(sel.getName());
                tfAddress.setText(nz(sel.getAddress()));
                tfPhone.setText(nz(sel.getPhone()));
                tfGSTIN.setText(nz(sel.getGstin()));
                tfStateCode.setText(nz(sel.getStateCode()));
                if (chkSameAsBill.isSelected()) {
                    tfShipPhone.setText(nz(sel.getPhone()));
                }
                if (chkSameAsBill.isSelected()) copyBillToShip();
                recomputeMode();
                recalcAll();
            }
        });
        
     // ensure mode updates when user edits the billing state manually
        tfStateCode.textProperty().addListener((obs, oldVal, newVal) -> {
            recomputeMode();
            recalcAll();
        });

        // default checkbox = true
        chkSameAsBill.setSelected(true);
        chkSameAsBill.selectedProperty().addListener((obs, old, same) -> copyBillToShip());
        copyBillToShip();

        dpDate.setValue(LocalDate.now());

        // table bindings
        tableItems.setItems(items);
        colProduct.setCellValueFactory(c -> c.getValue().productName);
        colHSN.setCellValueFactory(c -> c.getValue().hsn);
        colQty.setCellValueFactory(c -> c.getValue().qty);
        colPrice.setCellValueFactory(c -> c.getValue().unitPrice);
        colDisc.setCellValueFactory(c -> c.getValue().discount);
        colGST.setCellValueFactory(c -> c.getValue().gstRate);
        colTaxable.setCellValueFactory(c -> c.getValue().taxableValue);
        colCGST.setCellValueFactory(c -> c.getValue().cgstAmount);
        colSGST.setCellValueFactory(c -> new SimpleDoubleProperty(
            c.getValue().sgstAmount.get() + c.getValue().utgstAmount.get()
        ));
        colIGST.setCellValueFactory(c -> c.getValue().igstAmount);
        colLine.setCellValueFactory(c -> c.getValue().lineTotal);

        btnAddItem.setOnAction(e -> onAddItem());
        btnRemoveItem.setOnAction(e -> {
            SaleItemVM sel = tableItems.getSelectionModel().getSelectedItem();
            if (sel != null) { items.remove(sel); recalcAll(); }
        });
        
        btnEditItem.setOnAction(e -> onEditSelectedItem());
	
	     // double-click to edit row
	     tableItems.setRowFactory(tv -> {
	         TableRow<SaleItemVM> row = new TableRow<>();
	         row.setOnMouseClicked(evt -> {
	             if (evt.getClickCount() == 2 && !row.isEmpty()) {
	                 onEditSelectedItem();
	             }
	         });
	         return row;
	     });
        
        btnSave.setOnAction(e -> onSave());

        tfInvoiceNo.setText(""); // blank, generated on save

        cbPayStatus.setItems(FXCollections.observableArrayList("CASH", "CREDIT"));
        cbPayStatus.getSelectionModel().select("CASH");

        cbPayMode.setItems(FXCollections.observableArrayList("Cash","UPI","Bank"));
        cbPayMode.getSelectionModel().select("Cash");

        cbPayStatus.valueProperty().addListener((obs, ov, nv) -> {
            cbPayMode.setDisable("CREDIT".equals(nv));
        });
    }


    @SuppressWarnings("unchecked")
	private void onAddItem() {
	    List<Product> products = productDao.findAll();
	    if (products.isEmpty()) { info("Add products first."); return; }
	
	    // Use new search dialog
	    Product p = SearchDialog.show(
	        "Select Product",
	        products,
	        new SearchColumn<>("Name", Product::getName),
	        new SearchColumn<>("HSN", Product::getHsnCode),
	        new SearchColumn<>("Unit", Product::getUnit)
	    );
	
	    if (p == null) return; // user cancelled
	
	    // Dialog for qty, price, discount, gst
	    Dialog<ButtonType> dlg = new Dialog<>();
	    dlg.setTitle("Add Sale Item");
	    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
	
	    TextField tfQty = new TextField();
	    TextField tfPrice = new TextField(String.valueOf(p.getSalePrice()));
	    TextField tfDisc = new TextField("0");
	    TextField tfGst = new TextField(String.valueOf(p.getGstRate()));
	
	    GridPane gp = new GridPane();
	    gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
	    gp.addRow(0, new Label("Product"), new Label(p.getName()));
	    gp.addRow(1, new Label("Qty*"), tfQty);
	    gp.addRow(2, new Label("Unit Price*"), tfPrice);
	    gp.addRow(3, new Label("Discount"), tfDisc);
	    gp.addRow(4, new Label("GST %*"), tfGst);
	    dlg.getDialogPane().setContent(gp);
	
	    Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
	    ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
	        try {
	            double qty = Double.parseDouble(tfQty.getText().trim());
	            double price = Double.parseDouble(tfPrice.getText().trim());
	            double disc = tfDisc.getText().isBlank() ? 0 : Double.parseDouble(tfDisc.getText().trim());
	            double gst = Double.parseDouble(tfGst.getText().trim());
	            if (qty <= 0 || price < 0 || disc < 0 || gst < 0) throw new NumberFormatException();
	
	            SaleItemVM vm = new SaleItemVM();
	            vm.productId = p.getId();
	            vm.productName.set(p.getName());
	            vm.hsn.set(nz(p.getHsnCode()));
	            vm.qty.set(qty);
	            vm.unitPrice.set(price);
	            vm.discount.set(disc);
	            vm.gstRate.set(gst);
	            recalcLine(vm);
	            items.add(vm);
	            recalcAll();
	        } catch (NumberFormatException ex) {
	            info("Enter valid numbers for Qty/Price/Discount/GST.");
	            ev.consume();
	        }
	    });
	
	    dlg.showAndWait();
	}


	private void onSave() {
	    if (items.isEmpty()) { info("Add at least one item."); return; }
	    
	 // REQUIRE customer (minimal change to match purchase flow)
	    Customer cust = cbCustomer.getValue();
	    if (cust == null) {
	        info("Select a customer.");
	        return;
	    }
	    
	 // Validate state first
	    String state = tfStateCode.getText().trim();
	    if (!state.matches("\\d{2}")) { info("Enter 2-digit State Code."); return; }


	    // proceed knowing cust != null
	    Sale s = new Sale();
	    s.setCustomerId(cust.getId());
	    s.setInvoiceDate(dpDate.getValue());
	    s.setBillingName(cust.getName());
	    s.setBillingPhone(tfPhone.getText().trim().isEmpty() ? null : tfPhone.getText().trim());
	    s.setBillingAddress(tfAddress.getText().trim());
	    s.setBillingGstin(tfGSTIN.getText().trim().isBlank() ? null : tfGSTIN.getText().trim());
	    s.setBillingStateCode(state);
	    s.setPaymentStatus(cbPayStatus.getValue());
	    s.setPaymentMode("CREDIT".equals(cbPayStatus.getValue()) ? null : cbPayMode.getValue());
	
	    s.setShiptoName(tfShipName.getText().trim().isEmpty() ? s.getBillingName() : tfShipName.getText().trim());
	    s.setShiptoAddress(tfShipAddress.getText().trim().isEmpty() ? s.getBillingAddress() : tfShipAddress.getText().trim());
	    s.setShiptoPhone(tfShipPhone.getText().trim().isEmpty() ? null : tfShipPhone.getText().trim());
	    s.setShiptoStateCode(tfShipState.getText().trim().isEmpty() ? s.getBillingStateCode() : tfShipState.getText().trim());
	
	    for (SaleItemVM vm : items) {
	        SaleItem it = new SaleItem();
	        it.setProductId(vm.productId);
	        it.setDescription(vm.productName.get());
	        it.setHsnCode(vm.hsn.get());
	        it.setQty(vm.qty.get());
	        it.setUnitPrice(vm.unitPrice.get());
	        it.setDiscountAmount(vm.discount.get());
	        it.setGstRate(vm.gstRate.get());
	        s.getItems().add(it);
	    }
	
	    try {
	        String pdfPath = salesService.saveSale(s);
	        tfInvoiceNo.setText(s.getInvoiceNo());
	        info("Sale saved. Invoice: " + s.getInvoiceNo());
	
	        // auto-open PDF
	        try {
	            java.awt.Desktop.getDesktop().open(new java.io.File(pdfPath));
	        } catch (Exception ex) {
	            ex.printStackTrace();
	            info("Failed to open PDF automatically: " + ex.getMessage());
	        }
	
	        // reset form state (we will run the reset BEFORE redirect so user sees cleared form if they Cancel)
	        cbCustomer.setValue(null);               // clear selected value
	        cbCustomer.getSelectionModel().clearSelection();
	        lblChosenCustomer.setText("");           // clear the visible label
	        tfAddress.clear(); tfGSTIN.clear(); tfStateCode.clear();
	        tfPhone.clear();
	        tfShipName.clear(); tfShipAddress.clear(); tfShipState.clear();
	        tfShipPhone.clear();
	        chkSameAsBill.setSelected(true);        // restore default
	        items.clear();
	        recalcAll();
	        tfInvoiceNo.clear();
	
	        // show redirect dialog (10 sec). On OK or timeout -> go to Dashboard. On Cancel -> stay on page (form already reset).
	        Node ownerNode = tableItems; // any node in this scene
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
	                    // if dashboard load fails, show info
	                    javafx.application.Platform.runLater(() -> info("Failed to open Dashboard: " + ex.getMessage()));
	                }
	            },
	            // onCancel -> refresh (keep user on Sale page). We re-initialize form values where needed.
	            () -> {
	                // nothing special is required because the form was already reset above.
	                // But if you want to pre-populate any defaults, do so here:
	                javafx.application.Platform.runLater(() -> {
	                    dpDate.setValue(LocalDate.now());
	                    cbPayStatus.getSelectionModel().select("CASH");
	                    cbPayMode.getSelectionModel().select("Cash");
	                    // items already cleared
	                });
	            }
	        );
	
	    } catch (Exception ex) {
	        ex.printStackTrace();
	        info("Failed: " + ex.getMessage());
	    }
	}


    // ---- calculations (live, in controller) ----
    private void recomputeMode() {
        String sc = tfStateCode.getText().trim();
        if (sc.length() == 2) {
            // Load shop state dynamically from settings
            String shopState = "27";
            try {
                shopState = new com.ppzpulse.dao.ShopSettingsDao().get().getStateCode().trim();
            } catch (Exception e) {
                // fallback
                shopState = "27";
            }

            if (shopState.equals(sc)) {
                // if same state → INTRA_SGST or INTRA_UTGST
                gstMode = SalesService.UT_NO_LEGISLATURE.contains(shopState)
                        ? "INTRA_UTGST"
                        : "INTRA_SGST";
            } else {
                // different state → INTER_IGST
                gstMode = "INTER_IGST";
            }
        }
    }


    private void recalcLine(SaleItemVM vm) {
        double taxable = Math.max(0, vm.qty.get()*vm.unitPrice.get() - vm.discount.get());
        double rate = vm.gstRate.get();
        vm.taxableValue.set(round2(taxable));
        vm.cgstAmount.set(0); vm.sgstAmount.set(0); vm.utgstAmount.set(0); vm.igstAmount.set(0);

        if ("INTER_IGST".equals(gstMode)) {
            // interstate => IGST only
            vm.igstAmount.set(round2(taxable * rate/100.0));
        } else if ("INTRA_UTGST".equals(gstMode)) {
            // intra in a union territory => CGST + UTGST (UTGST replaces SGST)
            double half = rate / 2.0;
            vm.cgstAmount.set(round2(taxable * half/100.0));
            vm.utgstAmount.set(round2(taxable * half/100.0));
        } else {
            // default: intra regular state => CGST + SGST
            double half = rate / 2.0;
            vm.cgstAmount.set(round2(taxable * half/100.0));
            vm.sgstAmount.set(round2(taxable * half/100.0));
        }
        double lineTax = vm.cgstAmount.get()+vm.sgstAmount.get()+vm.utgstAmount.get()+vm.igstAmount.get();
        vm.lineTotal.set(round2(taxable + lineTax));
    }

    private void recalcAll() {
        // recalc line-level values first
        items.forEach(this::recalcLine);

        double taxable = items.stream().mapToDouble(i -> i.taxableValue.get()).sum();
        double cgst = items.stream().mapToDouble(i -> i.cgstAmount.get()).sum();
        double sgstut = items.stream().mapToDouble(i -> i.sgstAmount.get() + i.utgstAmount.get()).sum();
        double igst = items.stream().mapToDouble(i -> i.igstAmount.get()).sum();
        double grand = taxable + cgst + sgstut + igst;

        // update labels (formatted)
        lblTaxable.setText(fmt(taxable));
        lblCGST.setText(fmt(cgst));
        lblSGSTUT.setText(fmt(sgstut));
        lblIGST.setText(fmt(igst));
        lblGrand.setText(fmt(grand));

        // Show only IGST row when IGST > 0 (use epsilon to avoid floating point noise),
        // otherwise show CGST + SGST/UTGST rows. Also toggle 'managed' so GridPane collapses rows.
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

    private static String fmt(double v) { return String.format("%.2f", v); }
    private static double round2(double v) { return Math.round(v*100.0)/100.0; }
    private static void info(String m) { new Alert(Alert.AlertType.INFORMATION, m, ButtonType.OK).showAndWait(); }
    private static String nz(String s) { return s == null ? "" : s; }

    public static class SaleItemVM {
        int productId;
        final SimpleStringProperty productName = new SimpleStringProperty("");
        final SimpleStringProperty hsn = new SimpleStringProperty("");
        final SimpleDoubleProperty qty = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty unitPrice = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty discount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty gstRate = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty taxableValue = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty cgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty sgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty utgstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty igstAmount = new SimpleDoubleProperty(0);
        final SimpleDoubleProperty lineTotal = new SimpleDoubleProperty(0);
    }
    
    private void copyBillToShip() {
        if (chkSameAsBill.isSelected()) {
            // Billing Name should map to Ship To Name
            Customer cust = cbCustomer.getValue();
            String billName = (cust == null) ? "Cash Customer" : cust.getName();
            tfShipName.setText(billName);
            tfShipAddress.setText(tfAddress.getText());
            tfShipState.setText(tfStateCode.getText());

            // lock fields when auto-filled
            tfShipName.setDisable(true);
            tfShipAddress.setDisable(true);
            tfShipPhone.setDisable(true);
            tfShipState.setDisable(true);
        } else {
            // allow editing
            tfShipName.setDisable(false);
            tfShipAddress.setDisable(false);
            tfShipPhone.setDisable(false);
            tfShipState.setDisable(false);
        }
    }
    
    private void onEditSelectedItem() {
        SaleItemVM sel = tableItems.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select an item to edit."); return; }

        // If you later add persisted-sale editing, check here and warn if needed.
        // For now this controller treats sales as unsaved/new - edits are UI-only.
        SaleItemEditDialog.Result result = SaleItemEditDialog.showAndWait(
            tableItems.getScene().getWindow(),
            sel.productName.get(),
            sel.qty.get(),
            sel.unitPrice.get(),
            sel.discount.get(),
            sel.gstRate.get()
        );

        if (result != null && result.confirmed) {
            // apply changes to in-memory VM
            sel.qty.set(result.qty);
            sel.unitPrice.set(result.unitPrice);
            sel.discount.set(result.discount);
            sel.gstRate.set(result.gstRate);
            // recalc this line and totals
            recalcLine(sel);
            recalcAll();
        }
    }

}
