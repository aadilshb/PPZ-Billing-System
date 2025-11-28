package com.ppzpulse.ui;

import com.ppzpulse.dao.SupplierDao;
import com.ppzpulse.model.Supplier;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

public class SuppliersController {

    @FXML private TableView<Supplier> table;
    @FXML private TableColumn<Supplier, String> colName, colGSTIN, colPhone, colStateCode, colAddress;
    @FXML private Button btnAdd, btnEdit, btnDelete, btnRefresh, btnSearch;

    private final SupplierDao dao = new SupplierDao();
    private final ObservableList<Supplier> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getName())));
        colGSTIN.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getGstin())));
        colPhone.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getPhone())));
        colStateCode.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getStateCode())));
        colAddress.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getAddress())));

        table.setItems(data);
        load();

        btnAdd.setOnAction(e -> onAdd());
        btnEdit.setOnAction(e -> onEdit());
        btnDelete.setOnAction(e -> onDelete());
        btnRefresh.setOnAction(e -> load());
        btnSearch.setOnAction(e -> onSearch());
    }

    private void load() { data.setAll(dao.findAll()); }

    private void onSearch() {
        @SuppressWarnings("unchecked")
		Supplier chosen = SearchDialog.show(
                "Search Suppliers",
                dao.findAll(),
                new SearchColumn<>("Name", Supplier::getName),
                new SearchColumn<>("GSTIN", Supplier::getGstin),
                new SearchColumn<>("Phone", Supplier::getPhone),
                new SearchColumn<>("State", Supplier::getStateCode),
                new SearchColumn<>("Address", Supplier::getAddress)
        );
        if (chosen != null) {
            table.getSelectionModel().select(chosen);
            table.scrollTo(chosen);
        }
    }

    private void onAdd() {
        Supplier s = new Supplier();
        if (editDialog("Add Supplier", s)) {
            try {
                dao.insert(s);
                load();
                info("Supplier added.");
            } catch (RuntimeException ex) {
                String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                if (causeMsg != null) {
                    if (causeMsg.contains("suppliers.phone")) {
                        info("Phone number already exists for another supplier.");
                    } else if (causeMsg.contains("suppliers.gstin")) {
                        info("GSTIN already exists for another supplier.");
                    } else {
                        info("Failed to add supplier.");
                    }
                }
            }
        }
    }

    private void onEdit() {
        Supplier selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { info("Select a row to edit."); return; }
        Supplier copy = copyOf(selected);
        if (editDialog("Edit Supplier", copy)) {
            copy.setId(selected.getId());
            try {
                dao.update(copy);
                load();
                info("Supplier updated.");
            } catch (RuntimeException ex) {
                String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                if (causeMsg != null) {
                    if (causeMsg.contains("suppliers.phone")) {
                        info("Phone number already exists for another supplier.");
                    } else if (causeMsg.contains("suppliers.gstin")) {
                        info("GSTIN already exists for another supplier.");
                    } else {
                        info("Failed to add supplier.");
                    }
                }
            }
        }
    }

    private void onDelete() {
        Supplier selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { info("Select a row to delete."); return; }
        if (confirm("Delete '" + selected.getName() + "'?")) {
            dao.delete(selected.getId());
            load();
        }
    }

    private boolean editDialog(String title, Supplier s) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfName  = new TextField(nz(s.getName()));
        TextField tfGstin = new TextField(nz(s.getGstin()));
        TextField tfPhone = new TextField(nz(s.getPhone()));
        TextArea  taAddr  = new TextArea(nz(s.getAddress())); taAddr.setPrefRowCount(3);
        TextField tfState = new TextField(nz(s.getStateCode())); // 2-digit state code

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Name*"), tfName);
        gp.addRow(1, new Label("GSTIN"), tfGstin);
        gp.addRow(2, new Label("Phone"), tfPhone);
        gp.addRow(3, new Label("State Code*"), tfState);
        gp.addRow(4, new Label("Address"), taAddr);

        dlg.getDialogPane().setContent(gp);

        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String name = tfName.getText().trim();
            String state = tfState.getText().trim();
            if (name.isEmpty()) { info("Name is required."); ev.consume(); return; }
            if (state.isEmpty() || !state.matches("\\d{2}")) {
                info("Enter a valid 2-digit GST state code (e.g., 27 for Maharashtra).");
                ev.consume(); return;
            }
            String gstin = tfGstin.getText().trim();
            if (!gstin.isEmpty() && !gstin.matches("[A-Z0-9]{15}")) {
                info("GSTIN must be 15 alphanumeric uppercase characters.");
                ev.consume(); return;
            }
            s.setName(name);
            s.setGstin(gstin.isEmpty() ? null : gstin);
            s.setPhone(tfPhone.getText().trim());
            s.setAddress(taAddr.getText().trim());
            s.setStateCode(state);
            s.setActive(true);
        });

        return dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private Supplier copyOf(Supplier x) {
        Supplier s = new Supplier();
        s.setName(x.getName());
        s.setGstin(x.getGstin());
        s.setPhone(x.getPhone());
        s.setAddress(x.getAddress());
        s.setStateCode(x.getStateCode());
        s.setActive(x.isActive());
        return s;
    }

    private void info(String msg) { new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait(); }
    private boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.OK, ButtonType.CANCEL)
                .showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
    private String nz(String v) { return v == null ? "" : v; }
}
