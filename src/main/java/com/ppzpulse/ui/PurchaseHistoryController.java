package com.ppzpulse.ui;

import com.ppzpulse.dao.PurchaseDao;
import com.ppzpulse.dao.SupplierDao;
import com.ppzpulse.model.*;
import com.ppzpulse.service.PurchaseService;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.time.LocalDate;

public class PurchaseHistoryController {

    @FXML private Button btnChooseSupplier, btnClearSupplier;
    @FXML private DatePicker dpFrom, dpTo;
    @FXML private Button btnRefresh;
    
    @FXML private ComboBox<String> cbStatus;
    @FXML private Button btnCancel;  // already referenced via fx:id in new FXML

    @FXML private TableView<PurchaseSummary> tablePurchases;
    @FXML private TableColumn<PurchaseSummary, LocalDate> colDate;
    @FXML private TableColumn<PurchaseSummary, String> colInvNo, colSupp, colNotes;
    @FXML private TableColumn<PurchaseSummary, Number> colTaxable, colCGST, colSGST, colIGST, colGrand;

    @FXML private TableView<PurchaseItem> tableItems;
    @FXML private TableColumn<PurchaseItem, String> colPName, colHSN;
    @FXML private TableColumn<PurchaseItem, Number> colQty, colCost, colGSTR, colTaxable2, colTax, colLine;
    
    @FXML private TableColumn<PurchaseSummary, String> colStatus;
    @FXML private TableColumn<PurchaseSummary, String> colCancelReason;

    private final SupplierDao supplierDao = new SupplierDao();
    private final PurchaseDao purchaseDao = new PurchaseDao();
    private final PurchaseService purchaseService = new PurchaseService();

    private final ObservableList<PurchaseSummary> purchases = FXCollections.observableArrayList();
    private final ObservableList<PurchaseItem> items = FXCollections.observableArrayList();

    private Supplier selectedSupplier;

    @SuppressWarnings("unchecked")
	@FXML
	private void initialize() {
	    // Status combo: Active / Cancelled / All
	    cbStatus.setItems(FXCollections.observableArrayList("Active", "Cancelled", "All"));
	    cbStatus.getSelectionModel().select("Active");
	    cbStatus.setOnAction(e -> {
	        // when status changes we reload and toggle visibility of cancel reason column
	        boolean showCancelReason = !"Active".equalsIgnoreCase(cbStatus.getSelectionModel().getSelectedItem());
	        // TableColumn has setVisible; use it to hide header & cells
	        colCancelReason.setVisible(showCancelReason);
	        colStatus.setVisible(showCancelReason); // if you prefer hide status column as well when Active, change accordingly
	        reload();
	    });
	
	    // Purchases table bindings (same as before)
	    tablePurchases.setItems(purchases);
	    colDate.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getInvoiceDate()));
	    colInvNo.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getInvoiceNo())));
	    colSupp.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getSupplierName())));
	    colTaxable.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getTaxableAmount()));
	    colCGST.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCgstAmount()));
	    colSGST.setCellValueFactory(c -> new SimpleDoubleProperty(
	            c.getValue().getSgstAmount() + c.getValue().getUtgstAmount()));
	    colIGST.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getIgstAmount()));
	    colGrand.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGrandTotal()));
	    colNotes.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getNotes())));
	    
	    // Status column binding
	    colStatus.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getStatus())));
	    // Cancel reason binding
	    colCancelReason.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getCancelReason())));
	
	    // Optional: style Cancelled rows (red + bold), show readable text
	    colStatus.setCellFactory(col -> new TableCell<>() {
	        @Override
	        protected void updateItem(String status, boolean empty) {
	            super.updateItem(status, empty);
	            if (empty || status == null) {
	                setText(null);
	                setStyle("");
	            } else {
	                String display = "CANCELLED".equalsIgnoreCase(status) ? "Cancelled" : "Active";
	                setText(display);
	                if ("CANCELLED".equalsIgnoreCase(status)) {
	                    setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
	                } else {
	                    setStyle("");
	                }
	            }
	        }
	    });
	
	    // Items table (same)
	    tableItems.setItems(items);
	    colPName.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getDescription())));
	    colHSN.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getHsnCode())));
	    colQty.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getQty()));
	    colCost.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getUnitCost()));
	    colGSTR.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGstRate()));
	    colTaxable2.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getTaxableValue()));
	    colTax.setCellValueFactory(c -> new SimpleDoubleProperty(
	            c.getValue().getCgstAmount() + c.getValue().getSgstAmount()
	                    + c.getValue().getIgstAmount() + c.getValue().getUtgstAmount()));
	    colLine.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getLineTotal()));
	
	    // Buttons
	    btnRefresh.setOnAction(e -> reload());
	    btnChooseSupplier.setOnAction(e -> {
	        Supplier s = SearchDialog.show("Choose Supplier",
	                supplierDao.findAll(),
	                new SearchColumn<>("Name", Supplier::getName),
	                new SearchColumn<>("GSTIN", Supplier::getGstin));
	        if (s != null) {
	            selectedSupplier = s;
	            btnChooseSupplier.setText("Supplier: " + s.getName());
	            reload();
	        }
	    });
	    btnClearSupplier.setOnAction(e -> {
	        selectedSupplier = null;
	        btnChooseSupplier.setText("Choose Supplier");
	        reload();
	    });
	
	    // Table selection: populate items and manage Cancel button enable state
	    tablePurchases.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
	        items.clear();
	        btnCancel.setDisable(true); // default
	        if (sel != null) {
	            items.setAll(purchaseDao.findItems(sel.getId()));
	            // disable Cancel if already CANCELLED
	            boolean isCancelled = "CANCELLED".equalsIgnoreCase(nz(sel.getStatus()));
	            btnCancel.setDisable(isCancelled);
	        }
	    });
	
	    // Cancel button action (same UX as your context menu)
	    btnCancel.setOnAction(e -> {
	        PurchaseSummary sel = tablePurchases.getSelectionModel().getSelectedItem();
	        if (sel == null) { info("Select a purchase row."); return; }
	
	        TextInputDialog dlg = new TextInputDialog();
	        dlg.setTitle("Cancel Purchase");
	        dlg.setHeaderText("Cancel Invoice: " + sel.getInvoiceNo());
	        dlg.setContentText("Reason (required):");
	        dlg.getEditor().setPromptText("Damaged / Duplicate invoice / Wrong entry ...");
	
	        dlg.showAndWait().ifPresent(reason -> {
	            if (reason == null || reason.trim().isEmpty()) {
	                info("Cancellation reason is required.");
	                return;
	            }
	            if (!confirm("Are you sure you want to CANCEL this purchase?\n\nInvoice: " + sel.getInvoiceNo())) return;
	            try {
	                purchaseService.cancelPurchase(sel.getId(), reason.trim());
	                info("Purchase cancelled.");
	                reload();
	            } catch (Exception ex) {
	                error("Cancel failed: " + ex.getMessage());
	            }
	        });
	    });
	
	    // Context menu: keep existing Cancel Purchase menu (no change) but ensure it still works
	    ContextMenu cm = new ContextMenu();
	    MenuItem miCancel = new MenuItem("Cancel Purchase");
	    miCancel.setOnAction(e -> {
	        PurchaseSummary sel = tablePurchases.getSelectionModel().getSelectedItem();
	        if (sel == null) { info("Select a purchase row."); return; }
	
	        TextInputDialog dlg = new TextInputDialog();
	        dlg.setTitle("Cancel Purchase");
	        dlg.setHeaderText("Cancel Invoice: " + sel.getInvoiceNo());
	        dlg.setContentText("Reason (required):");
	        dlg.getEditor().setPromptText("Damaged / Duplicate invoice / Wrong entry ...");
	
	        dlg.showAndWait().ifPresent(reason -> {
	            if (reason == null || reason.trim().isEmpty()) {
	                info("Cancellation reason is required.");
	                return;
	            }
	            if (!confirm("Are you sure you want to CANCEL this purchase?\n\nInvoice: " + sel.getInvoiceNo())) return;
	            try {
	                purchaseService.cancelPurchase(sel.getId(), reason.trim());
	                info("Purchase cancelled.");
	                reload();
	            } catch (Exception ex) {
	                error("Cancel failed: " + ex.getMessage());
	            }
	        });
	    });
	    cm.getItems().add(miCancel);
	    tablePurchases.setContextMenu(cm);
	
	    // Defaults: last 30 days
	    dpTo.setValue(LocalDate.now());
	    dpFrom.setValue(LocalDate.now().minusDays(30));

	 // Start: make sure cancel-reason is hidden for Active
	    boolean showCancelReason = !"Active".equalsIgnoreCase(cbStatus.getSelectionModel().getSelectedItem());
	    colCancelReason.setVisible(showCancelReason);
	    colStatus.setVisible(showCancelReason);

	    // Disable Cancel button initially until a row is selected
	    btnCancel.setDisable(true);

	    reload();
	}

    private void reload() {
        Integer sid = selectedSupplier == null ? null : selectedSupplier.getId();
        LocalDate from = dpFrom.getValue();
        LocalDate to = dpTo.getValue();

        // statusKey: ACTIVE / CANCELLED / ALL
        String status = cbStatus.getSelectionModel().getSelectedItem();
        String statusKey = "ALL";
        if (status == null || status.isBlank() || "Active".equalsIgnoreCase(status)) statusKey = "ACTIVE";
        else if ("Cancelled".equalsIgnoreCase(status)) statusKey = "CANCELLED";
        else if ("All".equalsIgnoreCase(status)) statusKey = "ALL";

        purchases.setAll(purchaseDao.findByFilters(sid, from, to, statusKey));
        items.clear();
        
     // ensure Cancel button is disabled after reload (will be enabled by selection listener)
        btnCancel.setDisable(true);
    }

    private boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO)
                .showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }
    private void info(String m){ new Alert(Alert.AlertType.INFORMATION,m,ButtonType.OK).showAndWait(); }
    private void error(String m){ new Alert(Alert.AlertType.ERROR,m,ButtonType.OK).showAndWait(); }

    private static String nz(String s) { return s == null ? "" : s; }
}