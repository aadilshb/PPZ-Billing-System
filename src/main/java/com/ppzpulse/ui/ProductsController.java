package com.ppzpulse.ui;

import com.ppzpulse.dao.ProductDao;
import com.ppzpulse.model.Product;
import com.ppzpulse.model.SearchColumn;
import com.ppzpulse.model.SearchDialog;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.geometry.Insets;

import java.util.Optional;

public class ProductsController {

    @FXML private TableView<Product> table;
    @FXML private TableColumn<Product, String> colName;
    @FXML private TableColumn<Product, String> colHSN;
    @FXML private TableColumn<Product, String> colUnit;
    @FXML private TableColumn<Product, Number> colGst;
    @FXML private TableColumn<Product, Number> colSalePrice;
    @FXML private TableColumn<Product, Number> colPurchasePrice;
    @FXML private TableColumn<Product, Number> colStock;
    @FXML private TableColumn<Product, Number> colMinStock;

    @FXML private Button btnSearch, btnAdd, btnEdit, btnDelete, btnRefresh;

    private final ProductDao dao = new ProductDao();
    private final ObservableList<Product> data = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        // Table bindings
        colName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getName()));
        colHSN.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getHsnCode()));
        colUnit.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getUnit()));
        colGst.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getGstRate()));
        colSalePrice.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getSalePrice()));
        colPurchasePrice.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getPurchasePrice()));
        colStock.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getStockQty()));
        colMinStock.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getMinStock()));

        table.setItems(data);
        load();

        // Buttons
        btnSearch.setOnAction(e -> onSearch());
        btnAdd.setOnAction(e -> onAdd());
        btnEdit.setOnAction(e -> onEdit());
        btnDelete.setOnAction(e -> onDelete());
        btnRefresh.setOnAction(e -> load());
    }

    private void load() { data.setAll(dao.findAll()); }

    private void onSearch() {
        @SuppressWarnings("unchecked")
		Product chosen = SearchDialog.show(
            "Search Products",
            data,
            new SearchColumn<>("Name", Product::getName),
            new SearchColumn<>("HSN", Product::getHsnCode),
            new SearchColumn<>("Unit", Product::getUnit),
            new SearchColumn<>("GST %", p -> String.valueOf(p.getGstRate())),
            new SearchColumn<>("Sale Price", p -> String.valueOf(p.getSalePrice()))
        );
        if (chosen != null) {
            table.getSelectionModel().select(chosen);
            table.scrollTo(chosen);
        }
    }

    private void onAdd() {
        Product p = new Product();
        if (showEditor("Add Product", p)) {
            dao.insert(p);
            load();
        }
    }

    private void onEdit() {
        Product selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { alert("Select a row to edit."); return; }
        Product copy = copyOf(selected);
        if (showEditor("Edit Product", copy)) {
            copy.setId(selected.getId());
            copy.setActive(selected.isActive());
            dao.update(copy);
            load();
        }
    }

    private void onDelete() {
        Product selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) { alert("Select a row to delete."); return; }
        if (confirm("Delete '" + selected.getName() + "'?")) {
            dao.delete(selected.getId());
            load();
        }
    }

    private boolean showEditor(String title, Product p) {
        Dialog<ButtonType> dlg = new Dialog<>();
        dlg.setTitle(title);
        dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField tfName = new TextField(nonNull(p.getName()));
        TextField tfHSN  = new TextField(nonNull(p.getHsnCode()));
        TextField tfUnit = new TextField(nonNull(p.getUnit()));
        TextField tfGst  = new TextField(p.getGstRate() == 0 ? "" : String.valueOf(p.getGstRate()));
        TextField tfSale = new TextField(p.getSalePrice() == 0 ? "" : String.valueOf(p.getSalePrice()));
        TextField tfCost = new TextField(p.getPurchasePrice() == 0 ? "" : String.valueOf(p.getPurchasePrice()));
        TextField tfQty  = new TextField(p.getStockQty() == 0 ? "" : String.valueOf(p.getStockQty()));
        TextField tfMin  = new TextField(p.getMinStock() == 0 ? "" : String.valueOf(p.getMinStock()));

        GridPane gp = new GridPane();
        gp.setHgap(10); gp.setVgap(8); gp.setPadding(new Insets(10));
        gp.addRow(0, new Label("Name*"), tfName);
        gp.addRow(1, new Label("HSN"), tfHSN);
        gp.addRow(2, new Label("Unit"), tfUnit);
        gp.addRow(3, new Label("GST %"), tfGst);
        gp.addRow(4, new Label("Sale Price"), tfSale);
        gp.addRow(5, new Label("Last Cost"), tfCost);
        gp.addRow(6, new Label("Stock Qty"), tfQty);
        gp.addRow(7, new Label("Min Stock"), tfMin);

        dlg.getDialogPane().setContent(gp);

        Button ok = (Button) dlg.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String name = tfName.getText().trim();
            if (name.isEmpty()) { alert("Name is required."); ev.consume(); return; }
            try {
                p.setName(name);
                p.setHsnCode(tfHSN.getText().trim());
                p.setUnit(tfUnit.getText().trim());
                p.setGstRate(parseDouble(tfGst.getText()));
                p.setSalePrice(parseDouble(tfSale.getText()));
                p.setPurchasePrice(parseDouble(tfCost.getText()));
                p.setStockQty(parseDouble(tfQty.getText()));
                p.setMinStock(parseDouble(tfMin.getText()));
                p.setActive(true);
            } catch (NumberFormatException ex) {
                alert("Enter valid numbers for GST/Prices/Qty.");
                ev.consume();
            }
        });

        return dlg.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private Product copyOf(Product s) {
        Product p = new Product();
        p.setName(s.getName());
        p.setHsnCode(s.getHsnCode());
        p.setUnit(s.getUnit());
        p.setGstRate(s.getGstRate());
        p.setSalePrice(s.getSalePrice());
        p.setPurchasePrice(s.getPurchasePrice());
        p.setStockQty(s.getStockQty());
        p.setMinStock(s.getMinStock());
        p.setActive(s.isActive());
        return p;
    }

    private static String nonNull(String v) { return v == null ? "" : v; }
    private static double parseDouble(String t) {
        if (t == null || t.isBlank()) return 0.0;
        return Double.parseDouble(t.trim());
    }

    private void alert(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait();
    }

    private boolean confirm(String msg) {
        return new Alert(Alert.AlertType.CONFIRMATION, msg, ButtonType.OK, ButtonType.CANCEL)
                .showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
}
