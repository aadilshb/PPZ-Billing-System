package com.ppzpulse.model;

import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import com.ppzpulse.ui.SearchDialogController;

/**
 * Generic SearchDialog wrapper to easily pick items from a list.
 */
public class SearchDialog {

    public static <T> T show(String title, List<T> data, SearchColumn<T>... columns) {
        return show(title, data, null, columns);
    }

    /**
     * Show search dialog. If addCallback is not null, the dialog will show "Add New"
     * which calls addCallback.get() and returns the created object (if not null).
     */
    public static <T> T show(String title, List<T> data, Supplier<T> addCallback, SearchColumn<T>... columns) {
        try {
            FXMLLoader loader = new FXMLLoader(SearchDialog.class.getResource("/ui/SearchDialog.fxml"));
            Stage stage = new Stage();
            stage.setTitle(title);
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(loader.load()));

            @SuppressWarnings("unchecked")
            SearchDialogController<T> controller = loader.getController();
            controller.init(data, Arrays.asList(columns), addCallback);

            stage.showAndWait();
            return controller.getSelected();
        } catch (Exception ex) {
            ex.printStackTrace();
            return null;
        }
    }
}