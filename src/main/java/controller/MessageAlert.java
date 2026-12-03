package controller;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.util.Optional;

public class MessageAlert {
    private MessageAlert() {}

    static Optional<ButtonType> showMessage(Stage owner, Alert.AlertType type, String header, String text, ButtonType... buttons) {
        Alert a = new Alert(type, text, buttons);
        a.initOwner(owner);
        a.setHeaderText(header);
        return a.showAndWait();
    }

    static void showErrorMessage(Stage owner, String text) {
        showMessage(owner, Alert.AlertType.ERROR, "Error", text);
    }

    static boolean showConfirmation(Stage owner, String header, String text) {
        Optional<ButtonType> conf = showMessage(owner, Alert.AlertType.CONFIRMATION, header, text, ButtonType.OK);

        return conf.equals(Optional.of(ButtonType.OK));
    }
}
