package com.ppzpulse.ui;

import com.ppzpulse.dao.SaleDao;
import com.ppzpulse.dao.CustomerDao;
import com.ppzpulse.model.Customer;
import com.ppzpulse.model.SaleItem;
import com.ppzpulse.model.SaleSummary;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import com.ppzpulse.service.SalesService;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * Sales history controller with Cancel Sale + Status filter support.
 *
 * Note: This controller expects SaleDao.findByFilters(Integer, LocalDate, LocalDate, String)
 * to exist (statusFilter = "ACTIVE" / "CANCELLED" / "ALL").
 * If you haven't updated SaleDao, add the small adapter:
 *
 * public List<SaleSummary> findByFilters(Integer customerId, LocalDate from, LocalDate to) {
 *     return findByFilters(customerId, from, to, "ACTIVE");
 * }
 */
public class SalesHistoryController {

    @FXML private Label lblCustomer;
    @FXML private Button btnSearchCustomer, btnClearCustomer;
    @FXML private DatePicker dpFrom, dpTo;
    @FXML private Button btnRefresh, btnOpenPdf;
    @FXML private Button btnReprint, btnCancel;
    @FXML private ComboBox<String> cbStatus;

    @FXML private TableView<SaleSummary> tableSales;
    @FXML private TableColumn<SaleSummary, LocalDate> colDate;
    @FXML private TableColumn<SaleSummary, String> colInvNo, colCust, colPay;
    @FXML private TableColumn<SaleSummary, Number> colTaxable, colCGST, colSGST, colIGST, colGrand;

    @FXML private TableView<SaleItem> tableItems;
    @FXML private TableColumn<SaleItem, String> colPName, colHSN;
    @FXML private TableColumn<SaleItem, Number> colQty, colPrice, colDisc, colGSTR, colTaxable2, colTax, colLine;
    @FXML private TableColumn<SaleSummary, String> colStatus;
    
    @FXML private TableColumn<SaleSummary, String> colCancelReason; // <-- new

    private final CustomerDao customerDao = new CustomerDao();
    private final SaleDao saleDao = new SaleDao();
    private final SalesService salesService = new SalesService();

    private final ObservableList<SaleSummary> sales = FXCollections.observableArrayList();
    private final ObservableList<SaleItem> items = FXCollections.observableArrayList();

    private Customer selectedCustomer;

    @FXML
    private void initialize() {
        // Status combo
    	// Status combo
    	cbStatus.setItems(FXCollections.observableArrayList("Active", "Cancelled", "All"));
    	cbStatus.getSelectionModel().select("Active");

    	// When status changes, reload data AND show/hide the Cancel Reason column.
    	// We set both visible and managed so the header disappears and layout adjusts.
    	cbStatus.setOnAction(e -> {
    	    String sel = cbStatus.getSelectionModel().getSelectedItem();
    	    boolean showCancelReason = sel != null && !sel.equalsIgnoreCase("Active");
    	    if (colCancelReason != null) {
    	    	colCancelReason.setVisible(showCancelReason);
    	    }
    	    reload();
    	});

        // Search Customer
        btnSearchCustomer.setOnAction(e -> {
            List<Customer> customers = customerDao.findAll();
            @SuppressWarnings("unchecked")
            Customer c = SearchDialog.show("Select Customer", customers,
                    new SearchColumn<>("Name", Customer::getName),
                    new SearchColumn<>("Phone", Customer::getPhone),
                    new SearchColumn<>("GSTIN", Customer::getGstin));
            if (c != null) {
                selectedCustomer = c;
                lblCustomer.setText(c.getName());
                reload();
            }
        });
        btnClearCustomer.setOnAction(e -> {
            selectedCustomer = null;
            lblCustomer.setText("(All)");
            reload();
        });

        // sales table
        tableSales.setItems(sales);
        colDate.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getInvoiceDate()));
        colInvNo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getInvoiceNo()));
        colCust.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getCustomerName())));
        colTaxable.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getTaxableAmount()));
        colCGST.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCgstAmount()));
        colSGST.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getSgstAmount() + c.getValue().getUtgstAmount()));
        colIGST.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getIgstAmount()));
        colGrand.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGrandTotal()));
        colPay.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getPaymentMode())));
        colStatus.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getStatus())));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(status.equalsIgnoreCase("CANCELLED") ? "Cancelled" : "Active");
                    if (status.equalsIgnoreCase("CANCELLED")) {
                        setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
                    } else {
                        setStyle("");
                    }
                }
            }
        });
        colCancelReason.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getCancelReason())));
        colCancelReason.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String reason, boolean empty) {
                super.updateItem(reason, empty);
                if (empty || reason == null || reason.isBlank()) {
                    setText(null);
                    setTooltip(null);
                } else {
                    // show a short preview in cell (e.g. first 60 chars)
                    String preview = reason.length() > 60 ? reason.substring(0, 57) + "..." : reason;
                    setText(preview);
                    Tooltip t = new Tooltip(reason);
                    t.setWrapText(true);
                    t.setMaxWidth(400);
                    setTooltip(t);
                }
            }
        });

        // items
        tableItems.setItems(items);
        colPName.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getDescription())));
        colHSN.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getHsnCode())));
        colQty.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getQty()));
        colPrice.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getUnitPrice()));
        colDisc.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getDiscountAmount()));
        colGSTR.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getGstRate()));
        colTaxable2.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getTaxableValue()));
        colTax.setCellValueFactory(c -> new SimpleDoubleProperty(
                c.getValue().getCgstAmount()+c.getValue().getSgstAmount()
                        + c.getValue().getIgstAmount()+c.getValue().getUtgstAmount()
        ));
        colLine.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getLineTotal()));

        // interactions
        btnRefresh.setOnAction(e -> reload());

        tableSales.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
            items.clear();
            btnOpenPdf.setDisable(true);
            btnReprint.setDisable(true);
            btnCancel.setDisable(true);

            if (sel != null) {
                items.setAll(saleDao.findItems(sel.getId()));
                String path = saleDao.getPdfPath(sel.getId());

                boolean isCancelled = "CANCELLED".equalsIgnoreCase(nz(sel.getStatus()));

                // Open PDF allowed whenever a PDF exists (even for cancelled sales)
                btnOpenPdf.setDisable(path == null || path.isBlank());

                // Reprint always allowed
                btnReprint.setDisable(false);

                // Cancel button disabled for already-cancelled rows
                btnCancel.setDisable(isCancelled);

                // show a tooltip if invoice is cancelled and we still allow open
                if (isCancelled) {
                    btnOpenPdf.setTooltip(new Tooltip("Invoice is cancelled — this opens the cancelled PDF."));
                } else {
                    btnOpenPdf.setTooltip(null);
                }

                btnOpenPdf.setOnAction(ev -> openPdf(path));
                btnReprint.setOnAction(ev -> reprintInvoice(sel.getId()));
                btnCancel.setOnAction(ev -> performCancel(sel));
            }
        });

        // context menu: Cancel Sale / Delete Invoice PDF (kept for right-click)
        ContextMenu cm = new ContextMenu();
        MenuItem miCancelSale = new MenuItem("Cancel Sale");
        MenuItem miDeletePdf  = new MenuItem("Delete Invoice PDF");

        miCancelSale.setOnAction(e -> {
            SaleSummary sel = tableSales.getSelectionModel().getSelectedItem();
            if (sel == null) { alertInfo("Select a sale row."); return; }
            performCancel(sel);
        });

        miDeletePdf.setOnAction(e -> {
            SaleSummary sel = tableSales.getSelectionModel().getSelectedItem();
            if (sel == null) { alertInfo("Select a sale row."); return; }
            String path = saleDao.getPdfPath(sel.getId());
            if (path == null || path.isBlank()) { alertInfo("No PDF is linked for this invoice."); return; }
            if (!confirm("Delete invoice PDF file?\n\n" + path + "\n\n(Record will be kept)")) return;
            try {
                try { new File(path).delete(); } catch (Exception ignore) {}
                saleDao.clearPdfPath(sel.getId());
                alertInfo("PDF removed.");
                // refresh selection state
                String currentPath = saleDao.getPdfPath(sel.getId());
                btnOpenPdf.setDisable(currentPath == null || currentPath.isBlank());
            } catch (Exception ex) {
                alertError("Failed to remove PDF: " + ex.getMessage());
            }
        });

        cm.getItems().addAll(miCancelSale, miDeletePdf);
        tableSales.setContextMenu(cm);

        // default range: last 30 days
        dpTo.setValue(LocalDate.now());
        dpFrom.setValue(LocalDate.now().minusDays(30));

        // initial load
        btnClearCustomer.fire();
    }

    private void performCancel(SaleSummary sel) {
        if (sel == null) return;

        // Confirm first
        if (!confirm("Are you sure you want to CANCEL this sale?\n\nInvoice: " + sel.getInvoiceNo())) return;

        // Reason required (consistent with your UX)
        TextInputDialog dlg = new TextInputDialog();
        dlg.setTitle("Cancel Sale");
        dlg.setHeaderText("Cancel Invoice: " + sel.getInvoiceNo());
        dlg.setContentText("Reason (required):");
        dlg.getEditor().setPromptText("Customer returned goods / Wrong entry / ...");

        dlg.showAndWait().ifPresent(reason -> {
            if (reason == null || reason.trim().isEmpty()) {
                alertInfo("Cancellation reason is required.");
                return;
            }
            try {
                salesService.cancelSale(sel.getId(), reason.trim());
                alertInfo("Sale cancelled.");
                reload();
            } catch (Exception ex) {
                alertError("Cancel failed: " + ex.getMessage());
            }
        });
    }

    private void reload() {
	    Integer cid = selectedCustomer == null ? null : selectedCustomer.getId();
	    LocalDate from = dpFrom.getValue();
	    LocalDate to = dpTo.getValue();
	
	    // status key: ACTIVE / CANCELLED / ALL
	    String status = cbStatus.getSelectionModel().getSelectedItem();
	    String statusKey = "ALL";
	    if (status == null || status.isBlank() || "Active".equalsIgnoreCase(status)) statusKey = "ACTIVE";
	    else if ("Cancelled".equalsIgnoreCase(status)) statusKey = "CANCELLED";
	    else if ("All".equalsIgnoreCase(status)) statusKey = "ALL";
	
	    // Ensure CancelReason column visibility matches status selection
	    boolean showCancelReason = !"ACTIVE".equalsIgnoreCase(statusKey);
	    if (colCancelReason != null) {
	    	colCancelReason.setVisible(showCancelReason);
	    }
	
	    // Use the 4-arg findByFilters (please ensure SaleDao has it)
	    List<SaleSummary> loaded = saleDao.findByFilters(cid, from, to, statusKey);
	    sales.setAll(loaded);
	    items.clear();
	    btnOpenPdf.setDisable(true);
	    btnReprint.setDisable(true);
	    btnCancel.setDisable(true);
	}

    private void openPdf(String path) {
        try {
            if (path == null || path.isBlank()) return;
            java.awt.Desktop.getDesktop().open(new java.io.File(path));
        } catch (Exception ex) {
            alertError("Cannot open PDF: " + ex.getMessage());
        }
    }

    private void reprintInvoice(int saleId) {
        // Confirmation dialog with checkbox
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Reprint Invoice");
        alert.setHeaderText("Do you want to reprint this invoice?");
        alert.setContentText("Invoice will be regenerated.");

        CheckBox chkDuplicate = new CheckBox("Mark as Duplicate Copy");
        // Put the checkbox below the message
        VBox box = new VBox();
        box.setSpacing(8);
        Label lbl = new Label("Invoice will be regenerated.");
        box.getChildren().addAll(lbl, chkDuplicate);
        alert.getDialogPane().setContent(box);

        alert.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);

        alert.showAndWait().ifPresent(res -> {
            if (res == ButtonType.OK) {
                boolean duplicate = chkDuplicate.isSelected();
                try {
                    com.ppzpulse.model.Sale fullSale = saleDao.findFullSale(saleId); // <-- load sale+items
                    com.ppzpulse.service.PdfService pdf = new com.ppzpulse.service.PdfService();
                    String outPath = pdf.generateInvoice(fullSale, duplicate);

                    // Update DB pdf_path (reuse saleDao helper that takes Connection)
                    try (java.sql.Connection c = com.ppzpulse.db.Database.getInstance().getConnection()) {
                        saleDao.updatePdfPath(c, saleId, outPath);
                    }

                    reload();
                    
                    openPdf(outPath);
                } catch (Exception ex) {
                    alertError("Reprint failed: " + ex.getMessage());
                }
            }
        });
    }

    private boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO)
                .showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private void alertInfo(String m){ new Alert(Alert.AlertType.INFORMATION,m,ButtonType.OK).showAndWait(); }
    private void alertError(String m){ new Alert(Alert.AlertType.ERROR,m,ButtonType.OK).showAndWait(); }

    private static String nz(String s) { return s == null ? "" : s; }
}