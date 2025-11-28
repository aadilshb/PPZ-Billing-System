package com.ppzpulse.ui;

import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.scene.Node;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.ppzpulse.model.SearchColumn;

/**
 * Controller for SearchDialog.fxml
 * Generic: supports optional "add new" callback (Supplier<T>)
 */
public class SearchDialogController<T> {

    @FXML private TextField tfSearch;
    @FXML private TableView<T> table;
    @FXML private Button btnOk, btnCancel, btnAdd;

    private ObservableList<T> masterData = FXCollections.observableArrayList();
    private List<SearchColumn<T>> columns;

    private T selected;
    private Supplier<T> addCallback; // optional

    /**
     * Initialize without an add callback
     */
    public void init(List<T> data, List<SearchColumn<T>> columns) {
        init(data, columns, null);
    }

    /**
     * Initialize with optional addCallback. If addCallback != null, "Add New" button is shown.
     */
    public void init(List<T> data, List<SearchColumn<T>> columns, Supplier<T> addCallback) {
        this.masterData.setAll(data);
        this.columns = columns;
        this.addCallback = addCallback;

        // Setup columns
        table.getColumns().clear();
        for (SearchColumn<T> colDef : columns) {
            TableColumn<T, String> col = new TableColumn<>(colDef.getHeader());
            col.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                    colDef.getExtractor().apply(c.getValue())
            ));
            col.setPrefWidth(150);
            table.getColumns().add(col);
        }

        table.setItems(FXCollections.observableArrayList(data));

        // Filter on typing
        tfSearch.textProperty().addListener((obs, old, val) -> {
            String query = val == null ? "" : val.toLowerCase();
            table.setItems(FXCollections.observableArrayList(
                    masterData.stream()
                            .filter(item -> matches(item, query))
                            .collect(Collectors.toList())
            ));
        });

        // Buttons
        btnOk.setOnAction(e -> {
            selected = table.getSelectionModel().getSelectedItem();
            close();
        });
        btnCancel.setOnAction(e -> {
            selected = null;
            close();
        });

        // Add button visibility and action
        if (addCallback == null) {
            btnAdd.setVisible(false);
            btnAdd.setManaged(false);
        } else {
            btnAdd.setVisible(true);
            btnAdd.setManaged(true);
            btnAdd.setOnAction(e -> {
                try {
                    // run add callback (dialog). If it returns object -> set as selected and close.
                    T created = addCallback.get();
                    if (created != null) {
                        // add to master data (so it shows up in search results, if needed)
                        masterData.add(created);
                        selected = created;
                        close();
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    // swallow - nothing fatal
                }
            });
        }
    }

    private boolean matches(T item, String query) {
        if (query.isBlank()) return true;
        for (SearchColumn<T> col : columns) {
            String val = col.getExtractor().apply(item);
            if (val != null && val.toLowerCase().contains(query)) {
                return true;
            }
        }
        return false;
    }

    private void close() {
        Stage stg = (Stage) table.getScene().getWindow();
        stg.close();
    }

    public T getSelected() { return selected; }
}