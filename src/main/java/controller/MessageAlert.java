package controller;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.net.URL;
import java.util.Optional;

/**
 * Helper for showing modal dialogs (information, error, confirmation) from the controllers.
 * <p>
 * The class only has static methods and cannot be instantiated.
 */
public class MessageAlert {

    /**
     * Prevents instantiation of this utility class.
     */
    private MessageAlert() {}

    /**
     * Shows a modal dialog and waits until the user closes it.
     * The dialog uses the application stylesheet ({@code /css/style.css}).
     *
     * @param owner  the window that owns the dialog; the dialog is centered on it and blocks it
     * @param type   the kind of dialog (information, warning, error, confirmation)
     * @param header the text shown in the header of the dialog
     * @param text   the message shown in the body of the dialog
     * @return the button the user pressed, or an empty {@code Optional} if the dialog was closed without one
     */
    static Optional<ButtonType> showMessage(Stage owner, Alert.AlertType type, String header, String text) {
        Alert a = new Alert(type, text);
        a.initOwner(owner);
        a.setHeaderText(header);
        URL css = MessageAlert.class.getResource("/css/style.css");
        if (css != null) {
            a.getDialogPane().getStylesheets().add(css.toExternalForm());
        }
        return a.showAndWait();
    }

    /**
     * Shows an error dialog with the header "Error".
     *
     * @param owner the window that owns the dialog
     * @param text  the error message
     */
    static void showErrorMessage(Stage owner, String text) {
        showMessage(owner, Alert.AlertType.ERROR, "Error", text);
    }

    /**
     * Asks the user to confirm an action with an OK / Cancel dialog.
     *
     * @param owner  the window that owns the dialog
     * @param header the question shown in the header of the dialog
     * @param text   details about the action being confirmed
     * @return {@code true} if the user pressed OK, {@code false} if they pressed Cancel or closed the dialog
     */
    static boolean showConfirmation(Stage owner, String header, String text) {
        Optional<ButtonType> conf = showMessage(owner, Alert.AlertType.CONFIRMATION, header, text);

        return conf.equals(Optional.of(ButtonType.OK));
    }
}
