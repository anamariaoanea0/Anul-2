package controller;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.net.URL;
import java.util.Optional;

/**
 * Utility class for displaying standardized, modal JavaFX alerts owned by a given UI node's window.
 */
public final class MessageAlert {

    private MessageAlert() {
    }

    /**
     * Displays a modal alert dialog of the specified type and waits for user interaction.
     *
     * @param owner   the UI node whose parent window owns this dialog, or null if none
     * @param type    the type of alert (e.g., ERROR, INFORMATION, CONFIRMATION)
     * @param header  the header text displayed in the dialog
     * @param message the main content message of the dialog
     * @param buttons optional custom buttons to display in the dialog
     * @return an Optional containing the ButtonType clicked by the user
     */
    public static Optional<ButtonType> show(Node owner, Alert.AlertType type, String header, String message, ButtonType... buttons) {
        Alert alert = new Alert(type, message, buttons);
        alert.setHeaderText(header);

        URL css = MessageAlert.class.getResource("/style.css");
        if (css != null) {
            alert.getDialogPane().getStylesheets().add(css.toExternalForm());
        }

        Window window = (owner == null || owner.getScene() == null) ? null : owner.getScene().getWindow();
        if (window != null) {
            alert.initOwner(window);
            if (window instanceof Stage stage) {
                ((Stage) alert.getDialogPane().getScene().getWindow()).getIcons().setAll(stage.getIcons());
            }
        }
        return alert.showAndWait();
    }

    /**
     * Displays a modal error alert dialog.
     *
     * @param owner   the UI node whose parent window owns this dialog, or null if none
     * @param header  the header text describing the error category
     * @param message the detailed error message
     */
    public static void error(Node owner, String header, String message) {
        show(owner, Alert.AlertType.ERROR, header, message);
    }

    /**
     * Displays a modal informational alert dialog.
     *
     * @param owner   the UI node whose parent window owns this dialog, or null if none
     * @param header  the header text of the notification
     * @param message the informational message
     */
    public static void info(Node owner, String header, String message) {
        show(owner, Alert.AlertType.INFORMATION, header, message);
    }

    /**
     * Displays a modal confirmation dialog with YES and NO buttons.
     *
     * @param owner   the UI node whose parent window owns this dialog, or null if none
     * @param header  the header text asking for confirmation
     * @param message the details of the action to be confirmed
     * @return true if the user clicked YES, false otherwise
     */
    public static boolean confirm(Node owner, String header, String message) {
        return show(owner, Alert.AlertType.CONFIRMATION, header, message, ButtonType.YES, ButtonType.NO)
                .orElse(ButtonType.NO) == ButtonType.YES;
    }
}