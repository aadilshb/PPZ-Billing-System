package com.ppzpulse.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Small reusable dialog showing a countdown and OK / Cancel buttons.
 * - onOk.run() is called if user clicks OK or countdown reaches zero.
 * - onCancel.run() is called if user clicks Cancel.
 */
public class RedirectDialog {

    /**
     * Show dialog with countdown seconds. Blocks until user chooses or countdown expires.
     *
     * @param ownerNode node from which to obtain owner window (can be any node inside scene)
     * @param seconds initial countdown seconds
     * @param title dialog title
     * @param message base message before seconds (e.g. "Redirecting to Dashboard")
     * @param onOk runnable to call when OK or timeout
     * @param onCancel runnable to call when Cancel
     */
    public static void show(Node ownerNode, int seconds, String title, String message, Runnable onOk, Runnable onCancel) {
        Stage owner = null;
        if (ownerNode != null && ownerNode.getScene() != null && ownerNode.getScene().getWindow() instanceof Stage) {
            owner = (Stage) ownerNode.getScene().getWindow();
        }

        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle(title == null ? "" : title);

        Label lbl = new Label();
        lbl.setWrapText(true);
        lbl.setPrefWidth(380);

        Button btnOk = new Button("OK");
        Button btnCancel = new Button("Cancel");
        btnOk.setDefaultButton(true);
        btnCancel.setCancelButton(true);

        VBox vb = new VBox(12, lbl, new Separator(), new javafx.scene.layout.HBox(10, btnOk, btnCancel));
        vb.setPadding(new javafx.geometry.Insets(12));

        Scene s = new Scene(vb);
        dialog.setScene(s);

        final int[] sec = new int[] { seconds < 0 ? 10 : seconds };

        // update label
        Runnable updateLabel = () -> lbl.setText(message + " in " + sec[0] + " second" + (sec[0] == 1 ? "" : "s") + "...");
        updateLabel.run();

        // Use an array holder so the lambda can reference the timeline after it's created
        final Timeline[] timelineHolder = new Timeline[1];

        // Timeline countdown
        Timeline tl = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            sec[0] = sec[0] - 1;
            if (sec[0] < 0) {
                // timeout reached; stop and trigger OK
                Timeline tstop = timelineHolder[0];
                if (tstop != null) tstop.stop();
                dialog.close();
                try { if (onOk != null) onOk.run(); } catch (Exception ex) { ex.printStackTrace(); }
            } else {
                updateLabel.run();
            }
        }));
        tl.setCycleCount(Timeline.INDEFINITE);
        timelineHolder[0] = tl;

        btnOk.setOnAction(ev -> {
            Timeline tstop = timelineHolder[0];
            if (tstop != null) tstop.stop();
            dialog.close();
            try { if (onOk != null) onOk.run(); } catch (Exception ex) { ex.printStackTrace(); }
        });

        btnCancel.setOnAction(ev -> {
            Timeline tstop = timelineHolder[0];
            if (tstop != null) tstop.stop();
            dialog.close();
            try { if (onCancel != null) onCancel.run(); } catch (Exception ex) { ex.printStackTrace(); }
        });

        // start and show
        tl.playFromStart();
        dialog.showAndWait();
    }
}