package controller;

import domain.User;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import repository.Repository;
import repository.exceptions.RepositoryException;
import service.AuthService;
import service.AuthenticationException;

import java.util.function.Consumer;

/**
 * Controller of the login window ({@code login-view.fxml}).
 * <p>
 * The window stays open after a successful login, so several users can log in one after another,
 * each in a window of their own. The controller does not check the password itself: it only passes
 * the typed values to {@link AuthService#login(String, String)} and shows the error message, if any.
 * Opening the other windows is delegated to the application through the callbacks given in
 * {@link #setData(AuthService, Consumer, Runnable)}.
 */
public class LoginController {
    @FXML
    private TextField txtUsername;
    @FXML
    private PasswordField txtPassword;
    @FXML
    private Label lblError;

    private AuthService authService;
    private Consumer<User> onLogin;
    private Runnable onAdmin;

    /**
     * Creates the controller. It is called by the {@code FXMLLoader}.
     */
    public LoginController() {
    }

    /**
     * Gives the controller the authentication service and the actions that open the other windows.
     *
     * @param authService the service that checks the credentials
     * @param onLogin     called with the authenticated user; opens that user's window
     * @param onAdmin     opens the administration window
     */
    public void setData(AuthService authService, Consumer<User> onLogin, Runnable onAdmin) {
        this.authService = authService;
        this.onLogin = onLogin;
        this.onAdmin = onAdmin;
    }

    /**
     * Tries to log in with the typed username and password.
     * <p>
     * On success the fields are cleared and the user's window is opened; on failure the
     * message of the exception is shown under the fields and only the password is cleared.
     */
    @FXML
    private void handleLogin() {
        try {
            User user = authService.login(txtUsername.getText(), txtPassword.getText());
            lblError.setText("");
            txtUsername.clear();
            txtPassword.clear();
            txtUsername.requestFocus();
            onLogin.accept(user);
        } catch (AuthenticationException e) {
            lblError.setText(e.getMessage());
            txtPassword.clear();
        } catch (RepositoryException e) {
            lblError.setText("Eroare la baza de date: " + e.getMessage());
        }
    }

    /**
     * Opens the administration window (users table, friendships, reports).
     */
    @FXML
    private void handleAdmin() {
        onAdmin.run();
    }
}
