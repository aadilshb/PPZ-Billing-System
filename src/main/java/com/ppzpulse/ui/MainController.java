package com.ppzpulse.ui;

import com.ppzpulse.dao.ProductDao;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.Node;
import javafx.stage.Stage;

// import your AppLockManager
import com.ppzpulse.security.AppLockManager;

public class MainController {

    @FXML private Button btnDashboard, btnProducts, btnCustomers, btnSuppliers,
                       btnPurchases, btnPurchaseHistory, btnSales, btnReports,
                       btnSettings, btnSalesHistory, btnLock; // <-- added btnLock
    @FXML private StackPane contentArea;
    @FXML private Label lblStatus, lblVersion;

    private final ProductDao productDao = new ProductDao();

    @FXML
    private void initialize() {
        lblStatus.setText("Ready.");
        wireHandlers();
        openDashboard();

        // wire lock button
        if (btnLock != null) {
            btnLock.setOnAction(e -> {
                try {
                    AppLockManager.getInstance().lockNow();
                } catch (Exception ex) {
                    ex.printStackTrace();
                    // optional: show alert
                }
            });
        }
    }

    private void wireHandlers() {
        btnDashboard.setOnAction(e -> openDashboard());
        btnProducts.setOnAction(e -> loadIntoCenter("/ui/ProductsView.fxml", "Products"));
        btnCustomers.setOnAction(e -> loadIntoCenter("/ui/CustomersView.fxml", "Customers"));
        btnSuppliers.setOnAction(e -> loadIntoCenter("/ui/SuppliersView.fxml", "Suppliers"));
        btnPurchases.setOnAction(e -> loadIntoCenter("/ui/PurchasesView.fxml", "Purchases"));
        btnPurchaseHistory.setOnAction(e -> loadIntoCenter("/ui/PurchaseHistoryView.fxml", "Purchase History"));
        btnSales.setOnAction(e -> loadIntoCenter("/ui/SalesView.fxml", "Sales"));
        btnSalesHistory.setOnAction(e -> loadIntoCenter("/ui/SalesHistoryView.fxml", "Sales History"));
        btnReports.setOnAction(e -> loadIntoCenter("/ui/ReportsView.fxml", "Reports"));
        btnSettings.setOnAction(e -> loadIntoCenter("/ui/SettingsView.fxml", "Settings"));
    }

    private void openDashboard() {
        loadIntoCenter("/ui/DashboardView.fxml", "Dashboard");
    }

    private void loadIntoCenter(String fxmlPath, String title) {
        try {
            Node node = FXMLLoader.load(getClass().getResource(fxmlPath));
            contentArea.getChildren().setAll(node);
            updateLowStockStatus("Opened: " + title);
        } catch (Exception ex) {
            ex.printStackTrace();
            setContent(title + " (failed to load)");
        }
    }

    private void setContent(String name) {
        contentArea.getChildren().clear();
        Label l = new Label(name + " — coming soon");
        l.getStyleClass().add("headline");
        contentArea.getChildren().add(l);
        updateLowStockStatus("Opened: " + name);
    }

    private void updateLowStockStatus(String baseMsg) {
        int count = productDao.countLowStock();
        if (count > 0) {
            lblStatus.setText(baseMsg + " | ⚠️ " + count + " products below minimum stock");
            lblStatus.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
        } else {
            lblStatus.setText(baseMsg + " | Stock OK");
            lblStatus.setStyle("-fx-text-fill: grey; -fx-font-weight: bold;");
        }
    }

    /**
     * Optional helper: allow the main Application to hand us the primary Stage.
     * If called, this method will register the Stage with the AppLockManager.
     * Use this from Application.start(...) after loading the FXML:
     *
     *   FXMLLoader loader = new FXMLLoader(...MainView.fxml...);
     *   Parent root = loader.load();
     *   MainController ctrl = loader.getController();
     *   ctrl.setPrimaryStage(primaryStage);
     */
    public void setPrimaryStage(Stage stage) {
        if (stage == null) return;
        try {
            AppLockManager.getInstance().registerStage(stage);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}