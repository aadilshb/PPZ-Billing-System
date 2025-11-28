package com.ppzpulse;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) throws Exception {
        // load via FXMLLoader so we can access the controller
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ui/MainView.fxml"));
        Parent root = loader.load();
        // get controller instance
        com.ppzpulse.ui.MainController ctrl = loader.getController();

        Scene scene = new Scene(root, 900, 600);
        // Add CSS here (robust, no FXML quirks)
        scene.getStylesheets().add(getClass().getResource("/styles/app.css").toExternalForm());

        stage.setTitle("PPZ Billing and Inventory");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();

        // register primary stage with AppLockManager (so lock manager can hook scene & focus)
        // call this after stage.setScene/show so scene is available; MainController.setPrimaryStage handles nulls.
        ctrl.setPrimaryStage(stage);

        // Test DB bootstrap
        com.ppzpulse.db.Database db = com.ppzpulse.db.Database.getInstance();
        System.out.println("DB initialized at: " + System.getProperty("user.home") + "/PPZ_App_Data/data.db");
    }
    
    @Override
    public void stop() {
        try {
            var settings = new com.ppzpulse.dao.ShopSettingsDao().get();
            if (settings.isAutoBackupEnabled() && settings.getBackupDir() != null && !settings.getBackupDir().isBlank()) {
                var out = new com.ppzpulse.service.BackupService()
                        .backupDailyTo(java.nio.file.Paths.get(settings.getBackupDir()));
                if (out != null) {
                    System.out.println("Daily backup written to: " + out);
                }
            } else {
                System.out.println("Auto-backup disabled or backup folder not set. Skipping.");
            }
        } catch (Exception ex) {
            System.err.println("Auto-backup failed: " + ex.getMessage());
        }
    }

}
