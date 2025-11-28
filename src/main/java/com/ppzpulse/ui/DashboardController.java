package com.ppzpulse.ui;

import com.ppzpulse.dao.*;
import com.ppzpulse.model.Product;
import com.ppzpulse.service.PdfReportService;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.collections.*;

import java.time.LocalDate;
import java.util.List;

public class DashboardController {

    // Stats cards
    @FXML private Label lblSales, lblPurchases, lblCustomers, lblProducts;

    // Quick actions
    @FXML private Button btnNewSale, btnNewPurchase, btnDailyReport;

    // Low stock
    @FXML private Label lblLowStock;
    @FXML private TableView<Product> tblLowStock;
    @FXML private TableColumn<Product,String> colName, colHSN, colUnit;
    @FXML private TableColumn<Product,Number> colStock, colMin;

    private final ProductDao productDao = new ProductDao();
    private final SaleDao saleDao = new SaleDao();
    private final PurchaseDao purchaseDao = new PurchaseDao();
    private final CustomerDao customerDao = new CustomerDao();
    private final PdfReportService pdfReports = new PdfReportService();

    @FXML
    private void initialize() {
        // Table bindings
        colName.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getName()));
        colHSN.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getHsnCode()));
        colUnit.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getUnit()));
        colStock.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getStockQty()));
        colMin.setCellValueFactory(c -> new javafx.beans.property.SimpleDoubleProperty(c.getValue().getMinStock()));

     // 🔴 Highlight low stock rows
        tblLowStock.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Product item, boolean empty) {
                super.updateItem(item, empty);
                if (item == null || empty) {
                    setStyle("");
                    getStyleClass().remove("low-stock-row");
                } else if (item.getStockQty() < item.getMinStock()) {
                    if (!getStyleClass().contains("low-stock-row")) {
                        getStyleClass().add("low-stock-row");
                    }
                } else {
                    getStyleClass().remove("low-stock-row");
                }
            }
        });
        
        refreshStats();
        refreshLowStock();

        btnNewSale.setOnAction(e -> openView("/ui/SalesView.fxml"));
        btnNewPurchase.setOnAction(e -> openView("/ui/PurchasesView.fxml"));
        btnDailyReport.setOnAction(e -> generateDailyReport());
    }

    private void refreshStats() {
        LocalDate today = LocalDate.now();
        double sales = saleDao.totalByDate(today);
        double purch = purchaseDao.totalByDate(today);
        int custs = customerDao.findAll().size();
        int prods = productDao.findAll().size();

        lblSales.setText(String.format("₹ %.2f", sales));
        lblPurchases.setText(String.format("₹ %.2f", purch));
        lblCustomers.setText(String.valueOf(custs));
        lblProducts.setText(String.valueOf(prods));
    }

    private void refreshLowStock() {
        List<Product> low = productDao.findLowStock();
        tblLowStock.setItems(FXCollections.observableArrayList(low));
        if (low.isEmpty()) {
            lblLowStock.setText("✅ All products above minimum stock");
            lblLowStock.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
        } else {
            lblLowStock.setText("⚠️ Low Stock Alerts (" + low.size() + ")");
            lblLowStock.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
        }
    }

    private void openView(String fxml) {
        try {
            javafx.scene.Node node = javafx.fxml.FXMLLoader.load(getClass().getResource(fxml));
            ((javafx.scene.layout.StackPane) tblLowStock.getScene().lookup("#contentArea"))
                .getChildren().setAll(node);
        } catch (Exception ex) {
            new Alert(Alert.AlertType.ERROR,"Failed to open view: "+ex.getMessage()).showAndWait();
        }
    }

    private void generateDailyReport() {
        try {
            String path = pdfReports.generateDailyDetail(LocalDate.now());
            new Alert(Alert.AlertType.INFORMATION,"Saved:\n"+path).showAndWait();
            try { java.awt.Desktop.getDesktop().open(new java.io.File(path)); } catch (Exception ignore) {}
        } catch (Exception ex) {
            new Alert(Alert.AlertType.ERROR,"Failed: "+ex.getMessage()).showAndWait();
        }
    }
}
