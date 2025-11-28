package com.ppzpulse.ui;

import com.ppzpulse.dao.*;
import com.ppzpulse.model.*;
import com.ppzpulse.service.PdfReportService;
import com.ppzpulse.service.PdfService;

import javafx.beans.property.*;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.time.LocalDate;
import java.util.List;

public class ReportsController {

    @FXML private DatePicker dpFrom, dpTo;
    @FXML private ComboBox<String> cbGroupBy;
    @FXML private Button btnRefresh, btnDailyPdf, btnStatementPdf;
    @FXML private Button btnLowStockPdf;
    @FXML private Button btnOpenReceipt;
    @FXML private Button btnOpenPayment;

    // Sales/Purchase summaries
    @FXML private TableView<Object[]> tblSales, tblPurch, tblByCustomer, tblBySupplier;
    @FXML private TableColumn<Object[], String> colSKey, colPKey, colCust, colSupp;
    @FXML private TableColumn<Object[], Number> colSTaxable, colSCGST, colSSGSTUT, colSIGST, colSGrand;
    @FXML private TableColumn<Object[], Number> colPTaxable, colPCGST, colPSGSTUT, colPIGST, colPGrand;
    @FXML private TableColumn<Object[], Number> colCTaxable, colCCGST, colCSGSTUT, colCIGST, colCGrand;
    @FXML private TableColumn<Object[], Number> colSTaxable2, colSCGST2, colSSGSTUT2, colSIGST2, colSGrand2;

    // Ledger: Customer
    @FXML private Label lblCustSel;
    @FXML private Button btnSearchCust, btnClearCust;
    @FXML private DatePicker dpFromC, dpToC;
    @FXML private Button btnRefreshC, btnAddReceipt;
    @FXML private TableView<LedgerEntry> tblCustomer;
    @FXML private TableColumn<LedgerEntry,String> colCDate, colCType, colCRef;
    @FXML private TableColumn<LedgerEntry,Number> colCDebit, colCCredit, colCRun;
    @FXML private Label lblCOutstanding;

    // Ledger: Supplier
    @FXML private Label lblSuppSel;
    @FXML private Button btnSearchSupp, btnClearSupp;
    @FXML private DatePicker dpFromS, dpToS;
    @FXML private Button btnRefreshS, btnAddPayment;
    @FXML private TableView<LedgerEntry> tblSupplier;
    @FXML private TableColumn<LedgerEntry,String> colSDate, colSType, colSRef;
    @FXML private TableColumn<LedgerEntry,Number> colSDebit, colSCredit, colSRun;
    @FXML private Label lblSOutstanding;

    private final ReportDao reportDao = new ReportDao();
    private final LedgerDao ledgerDao = new LedgerDao();
    private final CustomerDao customerDao = new CustomerDao();
    private final SupplierDao supplierDao = new SupplierDao();
    private final PdfReportService pdfReports = new PdfReportService();
    private final CounterDao counterDao = new CounterDao();
    private final PdfService pdfService = new PdfService();

    private final ObservableList<Object[]> salesData = FXCollections.observableArrayList();
    private final ObservableList<Object[]> purchData = FXCollections.observableArrayList();
    private final ObservableList<Object[]> byCustData = FXCollections.observableArrayList();
    private final ObservableList<Object[]> bySuppData = FXCollections.observableArrayList();
    private final ObservableList<LedgerEntry> custData = FXCollections.observableArrayList();
    private final ObservableList<LedgerEntry> suppData = FXCollections.observableArrayList();

    private Customer selectedCustomer;
    private Supplier selectedSupplier;

    @SuppressWarnings("unchecked")
    @FXML
    private void initialize() {
        cbGroupBy.setItems(FXCollections.observableArrayList("DAY","MONTH"));
        cbGroupBy.getSelectionModel().select("DAY");

        dpTo.setValue(LocalDate.now());
        dpFrom.setValue(LocalDate.now());

        setupSummaryCols();
        tblSales.setItems(salesData);
        tblPurch.setItems(purchData);
        tblByCustomer.setItems(byCustData);
        tblBySupplier.setItems(bySuppData);

        btnRefresh.setOnAction(e -> reload());
        btnDailyPdf.setOnAction(e -> onDailyPdf());
        btnStatementPdf.setOnAction(e -> openStatementDialog());
        btnLowStockPdf.setOnAction(e -> onLowStockPdf());

        // === Ledger setup ===
        // Customer search
        btnSearchCust.setOnAction(e -> {
            List<Customer> customers = customerDao.findAll();
            Customer c = SearchDialog.show("Select Customer", customers,
                    new SearchColumn<>("Name", Customer::getName),
                    new SearchColumn<>("Phone", Customer::getPhone),
                    new SearchColumn<>("GSTIN", Customer::getGstin));
            if (c != null) {
                selectedCustomer = c;
                lblCustSel.setText(c.getName());
                reloadCustomer();
            }
        });
        btnClearCust.setOnAction(e -> {
            selectedCustomer = null;
            lblCustSel.setText("(All)");
            custData.clear();
            lblCOutstanding.setText("");
        });

        // Supplier search
        btnSearchSupp.setOnAction(e -> {
            List<Supplier> suppliers = supplierDao.findAll();
            Supplier s = SearchDialog.show("Select Supplier", suppliers,
                    new SearchColumn<>("Name", Supplier::getName),
                    new SearchColumn<>("Phone", Supplier::getPhone),
                    new SearchColumn<>("GSTIN", Supplier::getGstin));
            if (s != null) {
                selectedSupplier = s;
                lblSuppSel.setText(s.getName());
                reloadSupplier();
            }
        });
        btnClearSupp.setOnAction(e -> {
            selectedSupplier = null;
            lblSuppSel.setText("(All)");
            suppData.clear();
            lblSOutstanding.setText("");
        });

        dpToC.setValue(LocalDate.now()); dpFromC.setValue(LocalDate.now().minusDays(30));
        dpToS.setValue(LocalDate.now()); dpFromS.setValue(LocalDate.now().minusDays(30));

        tblCustomer.setItems(custData);
        colCDate.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().toString()));
        colCType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType()));
        colCRef.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getRef())));
        colCDebit.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getDebit()));
        colCCredit.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCredit()));
        colCRun.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getRunning()));

        tblSupplier.setItems(suppData);
        colSDate.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDate().toString()));
        colSType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType()));
        colSRef.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue().getRef())));
        colSDebit.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getDebit()));
        colSCredit.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCredit()));
        colSRun.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getRunning()));

        btnRefreshC.setOnAction(e -> reloadCustomer());
        btnRefreshS.setOnAction(e -> reloadSupplier());
        btnAddReceipt.setOnAction(e -> onAddReceipt());
        btnAddPayment.setOnAction(e -> onAddPayment());
        btnOpenReceipt.setOnAction(e -> onOpenReceipt());
        btnOpenPayment.setOnAction(e -> onOpenPayment());

        setupLedgerContextMenus();

        reload();
    }

    // --- Setup context menus for delete ---
    private void setupLedgerContextMenus() {
        ContextMenu cmCust = new ContextMenu();
        MenuItem miDeleteR = new MenuItem("Delete Receipt");
        miDeleteR.setOnAction(e -> {
            LedgerEntry sel = tblCustomer.getSelectionModel().getSelectedItem();
            if (sel!=null && sel.getId()>0 && sel.getType().startsWith("Receipt")) {
                if (confirm("Delete this receipt?")) {
                    ledgerDao.deleteReceipt(sel.getId());
                    reloadCustomer();
                }
            }
        });
        cmCust.getItems().add(miDeleteR);
        tblCustomer.setContextMenu(cmCust);

        ContextMenu cmSupp = new ContextMenu();
        MenuItem miDeleteP = new MenuItem("Delete Payment");
        miDeleteP.setOnAction(e -> {
            LedgerEntry sel = tblSupplier.getSelectionModel().getSelectedItem();
            if (sel!=null && sel.getId()>0 && sel.getType().startsWith("Payment")) {
                if (confirm("Delete this payment?")) {
                    ledgerDao.deletePayment(sel.getId());
                    reloadSupplier();
                }
            }
        });
        cmSupp.getItems().add(miDeleteP);
        tblSupplier.setContextMenu(cmSupp);
    }

    // --- Summary methods ---
    private void setupSummaryCols() {
        colSKey.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue()[0])));
        colSTaxable.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[1])));
        colSCGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[2])));
        colSSGSTUT.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[3])));
        colSIGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[4])));
        colSGrand.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[5])));

        colPKey.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue()[0])));
        colPTaxable.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[1])));
        colPCGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[2])));
        colPSGSTUT.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[3])));
        colPIGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[4])));
        colPGrand.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[5])));

        colCust.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue()[0])));
        colCTaxable.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[1])));
        colCCGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[2])));
        colCSGSTUT.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[3])));
        colCIGST.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[4])));
        colCGrand.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[5])));

        colSupp.setCellValueFactory(c -> new SimpleStringProperty(nz(c.getValue()[0])));
        colSTaxable2.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[1])));
        colSCGST2.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[2])));
        colSSGSTUT2.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[3])));
        colSIGST2.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[4])));
        colSGrand2.setCellValueFactory(c -> new SimpleDoubleProperty(num(c.getValue()[5])));
    }

    private void reload() {
        String group = cbGroupBy.getValue();
        String from = dpFrom.getValue().toString();
        String to   = dpTo.getValue().toString();

        salesData.setAll(reportDao.salesTotals(group, from, to));
        purchData.setAll(reportDao.purchaseTotals(group, from, to));
        byCustData.setAll(reportDao.salesByCustomer(from, to));
        bySuppData.setAll(reportDao.purchaseBySupplier(from, to));
    }

    // --- Ledger methods ---
    private void reloadCustomer() {
        custData.clear(); lblCOutstanding.setText("");
        if (selectedCustomer == null) return;
        List<LedgerEntry> rows = ledgerDao.customerLedger(selectedCustomer.getId(), dpFromC.getValue(), dpToC.getValue());
        custData.setAll(rows);
        double out = ledgerDao.customerOutstanding(selectedCustomer.getId(), dpToC.getValue());
        if (out > 0) lblCOutstanding.setText(String.format("Customer owes Shop ₹ %.2f", out));
        else if (out < 0) lblCOutstanding.setText(String.format("Shop owes Customer ₹ %.2f", Math.abs(out)));
        else lblCOutstanding.setText("Nil (settled)");
    }

    private void reloadSupplier() {
        suppData.clear(); lblSOutstanding.setText("");
        if (selectedSupplier == null) return;
        List<LedgerEntry> rows = ledgerDao.supplierLedger(selectedSupplier.getId(), dpFromS.getValue(), dpToS.getValue());
        suppData.setAll(rows);
        double out = ledgerDao.supplierOutstanding(selectedSupplier.getId(), dpToS.getValue());
        if (out > 0) lblSOutstanding.setText(String.format("Shop owes Supplier ₹ %.2f", out));
        else if (out < 0) lblSOutstanding.setText(String.format("Supplier owes Shop ₹ %.2f", Math.abs(out)));
        else lblSOutstanding.setText("Nil (settled)");
    }

    private void onAddReceipt() {
	    if (selectedCustomer == null) { info("Select a customer."); return; }
	    Dialog<ButtonType> dlg = new Dialog<>();
	    dlg.setTitle("Add Receipt");
	    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
	
	    DatePicker dp = new DatePicker(LocalDate.now());
	    TextField tfAmt = new TextField();
	    ComboBox<String> cbMode = new ComboBox<>(FXCollections.observableArrayList("Cash","UPI","Bank"));
	    cbMode.getSelectionModel().selectFirst();
	    TextField tfNotes = new TextField();
	
	    GridPane gp = new GridPane(); gp.setHgap(10); gp.setVgap(8); gp.setPadding(new javafx.geometry.Insets(10));
	    gp.addRow(0, new Label("Date*"), dp);
	    gp.addRow(1, new Label("Amount*"), tfAmt);
	    gp.addRow(2, new Label("Mode"), cbMode);
	    gp.addRow(3, new Label("Notes"), tfNotes);
	    dlg.getDialogPane().setContent(gp);
	
	    final double[] amtHolder = new double[1];
	    final String[] modeHolder = new String[1];
	    final String[] notesHolder = new String[1];
	    final LocalDate[] dateHolder = new LocalDate[1];
	    final com.ppzpulse.model.ReceiptVoucher[] rvHolder = new com.ppzpulse.model.ReceiptVoucher[1];
	
	    Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
	    ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
	        try {
	            double amt = Double.parseDouble(tfAmt.getText().trim());
	            if (amt <= 0) throw new NumberFormatException();
	            rvHolder[0] = ledgerDao.addReceipt(
	                    selectedCustomer.getId(), dp.getValue(), amt,
	                    cbMode.getValue(), tfNotes.getText().trim()
	            );
	
	            amtHolder[0] = amt;
	            modeHolder[0] = cbMode.getValue();
	            notesHolder[0] = tfNotes.getText().trim();
	            dateHolder[0] = dp.getValue();
	        } catch (Exception ex) {
	            info("Enter a valid positive amount."); ev.consume();
	        }
	    });
	
	    if (dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
	        reloadCustomer();
	        try {
	            String path = pdfService.generateReceiptVoucher(
	                    rvHolder[0].getVoucherNo(), dateHolder[0],
	                    selectedCustomer.getName(),
	                    selectedCustomer.getAddress(),
	                    selectedCustomer.getPhone(),
	                    selectedCustomer.getGstin(),
	                    amtHolder[0], modeHolder[0], notesHolder[0]);
	
	            // 🔹 Save path into DB
	            try (var c = com.ppzpulse.db.Database.getInstance().getConnection();
	                 var ps = c.prepareStatement("UPDATE receipts SET pdf_path=? WHERE id=?")) {
	                ps.setString(1, path);
	                ps.setInt(2, rvHolder[0].getId());
	                ps.executeUpdate();
	            }
	
	            java.awt.Desktop.getDesktop().open(new java.io.File(path));
	        } catch (Exception ex) {
	            error("Receipt voucher PDF failed: " + ex.getMessage());
	        }
	    }
	}
	
	private void onAddPayment() {
	    if (selectedSupplier == null) { info("Select a supplier."); return; }
	    Dialog<ButtonType> dlg = new Dialog<>();
	    dlg.setTitle("Add Payment");
	    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
	
	    DatePicker dp = new DatePicker(LocalDate.now());
	    TextField tfAmt = new TextField();
	    ComboBox<String> cbMode = new ComboBox<>(FXCollections.observableArrayList("Cash","UPI","Bank"));
	    cbMode.getSelectionModel().selectFirst();
	    TextField tfNotes = new TextField();
	
	    GridPane gp = new GridPane(); gp.setHgap(10); gp.setVgap(8); gp.setPadding(new javafx.geometry.Insets(10));
	    gp.addRow(0, new Label("Date*"), dp);
	    gp.addRow(1, new Label("Amount*"), tfAmt);
	    gp.addRow(2, new Label("Mode"), cbMode);
	    gp.addRow(3, new Label("Notes"), tfNotes);
	    dlg.getDialogPane().setContent(gp);
	
	    final double[] amtHolder = new double[1];
	    final String[] modeHolder = new String[1];
	    final String[] notesHolder = new String[1];
	    final LocalDate[] dateHolder = new LocalDate[1];
	    final com.ppzpulse.model.PaymentVoucher[] pvHolder = new com.ppzpulse.model.PaymentVoucher[1];
	
	    Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
	    ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
	        try {
	            double amt = Double.parseDouble(tfAmt.getText().trim());
	            if (amt <= 0) throw new NumberFormatException();
	            pvHolder[0] = ledgerDao.addPayment(
	                    selectedSupplier.getId(), dp.getValue(), amt,
	                    cbMode.getValue(), tfNotes.getText().trim()
	            );
	
	            amtHolder[0] = amt;
	            modeHolder[0] = cbMode.getValue();
	            notesHolder[0] = tfNotes.getText().trim();
	            dateHolder[0] = dp.getValue();
	        } catch (Exception ex) {
	            info("Enter a valid positive amount."); ev.consume();
	        }
	    });
	
	    if (dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
	        reloadSupplier();
	        try {
	            String path = pdfService.generatePaymentVoucher(
	                    pvHolder[0].getVoucherNo(), dateHolder[0],
	                    selectedSupplier.getName(),
	                    selectedSupplier.getAddress(),
	                    selectedSupplier.getPhone(),
	                    selectedSupplier.getGstin(),
	                    amtHolder[0], modeHolder[0], notesHolder[0]);
	
	            // 🔹 Save path into DB
	            try (var c = com.ppzpulse.db.Database.getInstance().getConnection();
	                 var ps = c.prepareStatement("UPDATE payments SET pdf_path=? WHERE id=?")) {
	                ps.setString(1, path);
	                ps.setInt(2, pvHolder[0].getId());
	                ps.executeUpdate();
	            }
	
	            java.awt.Desktop.getDesktop().open(new java.io.File(path));
	        } catch (Exception ex) {
	            error("Payment voucher PDF failed: " + ex.getMessage());
	        }
	    }
	}

    // --- Helpers ---
    private void onDailyPdf() {
        try {
            String path = pdfReports.generateDailyDetail(dpFrom.getValue());
            info("Saved:\n" + path);
            try { java.awt.Desktop.getDesktop().open(new java.io.File(path)); } catch (Exception ignore) {}
        } catch (Exception ex) { error("Failed: " + ex.getMessage()); }
    }

    @SuppressWarnings("unchecked")
    private void openStatementDialog() {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle("Generate Statement");
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        ComboBox<String> cbType = new ComboBox<>(FXCollections.observableArrayList("Customer", "Supplier"));
        cbType.getSelectionModel().selectFirst();
        DatePicker dpF = new DatePicker(dpFrom.getValue());
        DatePicker dpT = new DatePicker(dpTo.getValue());

        // Selected party reference
        final Customer[] selCust = new Customer[1];
        final Supplier[] selSupp = new Supplier[1];

        Button btnSearchCust = new Button("Search Customer");
        btnSearchCust.setOnAction(ev -> {
            Customer c = SearchDialog.show("Select Customer",
                    new CustomerDao().findAll(),
                    new SearchColumn<>("Name", Customer::getName),
                    new SearchColumn<>("GSTIN", Customer::getGstin),
                    new SearchColumn<>("Phone", Customer::getPhone));
            if (c != null) {
                selCust[0] = c;
                btnSearchCust.setText(c.getName());
            }
        });

        Button btnSearchSupp = new Button("Search Supplier");
        btnSearchSupp.setOnAction(ev -> {
            Supplier s = SearchDialog.show("Select Supplier",
                    new SupplierDao().findAll(),
                    new SearchColumn<>("Name", Supplier::getName),
                    new SearchColumn<>("GSTIN", Supplier::getGstin),
                    new SearchColumn<>("Phone", Supplier::getPhone));
            if (s != null) {
                selSupp[0] = s;
                btnSearchSupp.setText(s.getName());
            }
        });

        GridPane gp = new GridPane();
        gp.setHgap(10);
        gp.setVgap(8);
        gp.setPadding(new javafx.geometry.Insets(10));
        gp.addRow(0, new Label("Type"), cbType);
        gp.addRow(1, new Label("From"), dpF);
        gp.addRow(2, new Label("To"), dpT);
        gp.addRow(3, new Label("Customer"), btnSearchCust);
        gp.addRow(4, new Label("Supplier"), btnSearchSupp);
        dlg.getDialogPane().setContent(gp);

        // Toggle button enable/disable
        cbType.valueProperty().addListener((o, oldVal, newVal) -> {
            btnSearchCust.setDisable(!"Customer".equals(newVal));
            btnSearchSupp.setDisable(!"Supplier".equals(newVal));
        });
        cbType.getSelectionModel().select("Customer");
        btnSearchSupp.setDisable(true);

        // Validate OK
        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            if ("Customer".equals(cbType.getValue()) && selCust[0] == null) {
                info("Select a customer."); ev.consume();
            }
            if ("Supplier".equals(cbType.getValue()) && selSupp[0] == null) {
                info("Select a supplier."); ev.consume();
            }
        });

        if (dlg.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        try {
            String path;
            if ("Customer".equals(cbType.getValue())) {
                path = new PdfReportService().generateCustomerStatement(selCust[0],
                        dpF.getValue(), dpT.getValue());
            } else {
                path = new PdfReportService().generateSupplierStatement(selSupp[0],
                        dpF.getValue(), dpT.getValue());
            }
            info("Saved:\n" + path);
            try {
                java.awt.Desktop.getDesktop().open(new java.io.File(path));
            } catch (Exception ignore) {}
        } catch (Exception ex) {
            ex.printStackTrace();
            error("Failed: " + ex.getMessage());
        }
    }

    private boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.YES, ButtonType.NO)
                .showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    private void onLowStockPdf() {
        try {
            List<Product> low = new ProductDao().findLowStock();
            if (low.isEmpty()) {
                info("No low stock products to report.");
                return;
            }
            String path = pdfReports.generateLowStockReport(low);
            info("Saved:\n" + path);
            try { java.awt.Desktop.getDesktop().open(new java.io.File(path)); } catch (Exception ignore) {}
        } catch (Exception ex) {
            error("Failed: " + ex.getMessage());
        }
    }
    
    private void onOpenReceipt() {
        LedgerEntry sel = tblCustomer.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select a receipt entry."); return; }
        if (sel.getExtra() == null || sel.getExtra().isBlank()) {
            info("No PDF linked for this entry.");
            return;
        }
        try {
            java.awt.Desktop.getDesktop().open(new java.io.File(sel.getExtra()));
        } catch (Exception ex) {
            error("Cannot open PDF: " + ex.getMessage());
        }
    }

    private void onOpenPayment() {
        LedgerEntry sel = tblSupplier.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select a payment entry."); return; }
        if (sel.getExtra() == null || sel.getExtra().isBlank()) {
            info("No PDF linked for this entry.");
            return;
        }
        try {
            java.awt.Desktop.getDesktop().open(new java.io.File(sel.getExtra()));
        } catch (Exception ex) {
            error("Cannot open PDF: " + ex.getMessage());
        }
    }

    private static String nz(Object o) { return o==null? "" : o.toString(); }
    private static double num(Object o) { if (o==null) return 0; if (o instanceof Number n) return n.doubleValue(); try { return Double.parseDouble(o.toString()); } catch(Exception e){ return 0;} }
    private void info(String m){ new Alert(Alert.AlertType.INFORMATION,m,ButtonType.OK).showAndWait(); }
    private void error(String m){ new Alert(Alert.AlertType.ERROR,m,ButtonType.OK).showAndWait(); }
}