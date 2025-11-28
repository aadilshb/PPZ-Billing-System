package com.ppzpulse.ui;

import com.ppzpulse.dao.CustomerDao;
import com.ppzpulse.model.Customer;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

public class CustomersController {

    @FXML private TableView<Customer> table;
    @FXML private TableColumn<Customer, String> colName, colGSTIN, colPhone, colStateCode, colAddress;
    @FXML private Button btnAdd, btnEdit, btnDelete, btnRefresh, btnSearch;

    private final CustomerDao dao = new CustomerDao();
    private final ObservableList<Customer> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        colName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getName())));
        colGSTIN.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getGstin())));
        colPhone.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getPhone())));
        colStateCode.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getStateCode())));
        colAddress.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(nz(c.getValue().getAddress())));
        table.setItems(data);

        btnAdd.setOnAction(e -> onAdd());
        btnEdit.setOnAction(e -> onEdit());
        btnDelete.setOnAction(e -> onDelete());
        btnRefresh.setOnAction(e -> load());
        btnSearch.setOnAction(e -> onSearch());

        load();
    }

    private void load() { data.setAll(dao.findAll()); }

    private void onSearch() {
        @SuppressWarnings("unchecked")
		Customer chosen = SearchDialog.show(
                "Search Customers",
                dao.findAll(),
                new SearchColumn<>("Name", Customer::getName),
                new SearchColumn<>("GSTIN", Customer::getGstin),
                new SearchColumn<>("Phone", Customer::getPhone),
                new SearchColumn<>("State", Customer::getStateCode),
                new SearchColumn<>("Address", Customer::getAddress)
        );
        if (chosen != null) {
            table.getSelectionModel().select(chosen);
            table.scrollTo(chosen);
        }
    }

    private void onAdd() {
        Customer c = new Customer();
        if (editDialog("Add Customer", c)) {
            try {
                dao.insert(c);
                load();
                info("Customer added.");
            } catch (RuntimeException ex) {
                String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                if (causeMsg != null) {
                    if (causeMsg.contains("customers.phone")) {
                        info("Phone number already exists for another customer.");
                    } else if (causeMsg.contains("customers.gstin")) {
                        info("GSTIN already exists for another customer.");
                    } else {
                        info("Failed to add customer.");
                    }
                }
            }
        }
    }

    private void onEdit() {
        Customer sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select a row to edit."); return; }
        Customer c = copyOf(sel);
        if (editDialog("Edit Customer", c)) {
            c.setId(sel.getId());
            try {
                dao.update(c);
                load();
                info("Customer updated.");
            } catch (RuntimeException ex) {
                String causeMsg = ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage();
                if (causeMsg != null) {
                    if (causeMsg.contains("customers.phone")) {
                        info("Phone number already exists for another customer.");
                    } else if (causeMsg.contains("customers.gstin")) {
                        info("GSTIN already exists for another customer.");
                    } else {
                        info("Failed to add customer.");
                    }
                }
            }
        }
    }

    private void onDelete() {
        Customer sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { info("Select a row to delete."); return; }
        if (confirm("Delete '" + sel.getName() + "'?")) {
            dao.delete(sel.getId());
            load();
        }
    }

    private boolean editDialog(String title, Customer c) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfName  = new TextField(nz(c.getName()));
        TextField tfGstin = new TextField(nz(c.getGstin()));
        TextField tfPhone = new TextField(nz(c.getPhone()));
        TextArea  taAddr  = new TextArea(nz(c.getAddress())); taAddr.setPrefRowCount(3);
        TextField tfState = new TextField(nz(c.getStateCode())); // 2-digit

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
                info("Enter 2-digit GST state code (e.g., 27)."); ev.consume(); return;
            }
            String gstin = tfGstin.getText().trim();
            if (!gstin.isEmpty() && !gstin.matches("[A-Z0-9]{15}")) {
                info("GSTIN must be 15 alphanumeric uppercase characters."); ev.consume(); return;
            }
            c.setName(name);
            c.setGstin(gstin.isEmpty() ? null : gstin);
            c.setPhone(tfPhone.getText().trim());
            c.setAddress(taAddr.getText().trim());
            c.setStateCode(state);
            c.setActive(true);
        });

        return dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private Customer copyOf(Customer s) {
        Customer c = new Customer();
        c.setName(s.getName());
        c.setGstin(s.getGstin());
        c.setPhone(s.getPhone());
        c.setAddress(s.getAddress());
        c.setStateCode(s.getStateCode());
        c.setActive(s.isActive());
        return c;
    }

    private void info(String m) { new Alert(Alert.AlertType.INFORMATION, m, ButtonType.OK).showAndWait(); }
    private boolean confirm(String m) { return new Alert(Alert.AlertType.CONFIRMATION, m, ButtonType.OK, ButtonType.CANCEL)
            .showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK; }
    private String nz(String s) { return s == null ? "" : s; }
}
