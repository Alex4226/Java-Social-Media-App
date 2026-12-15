package controller;


import domain.User;
import domain.validators.ValidationException;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import repository.exceptions.RepositoryException;
import service.SocialNetworkService;

/**
 * Controller of the modal window used to add or edit a user ({@code user-form.fxml}).
 * <p>
 * The same form is used for both operations: it adds a new user when it receives
 * {@code null} and edits the given user otherwise.
 */
public class UserFormController {
    @FXML
    private TextField txtFirstName;
    @FXML
    private TextField txtLastName;
    @FXML
    private TextField txtEmail;

    private SocialNetworkService service;
    private User user;

    /**
     * Creates the controller. It is called by the FXML loader.
     */
    public UserFormController() {
    }

    /**
     * Sets the service and the user to edit; for editing, fills the fields with the user's data.
     * Must be called before the window is shown.
     *
     * @param service the social network service
     * @param user    the user to edit, or {@code null} to add a new user
     */
    public void setService(SocialNetworkService service, User user) {
        this.service = service;
        this.user = user;

        if (user != null) {
            txtFirstName.setText(user.getFirstName());
            txtLastName.setText(user.getLastName());
            txtEmail.setText(user.getEmail());
        }
    }

    /**
     * Adds or updates the user with the data from the fields and closes the window.
     * <p>
     * If the data is invalid ({@link ValidationException}), the database fails
     * ({@link RepositoryException}) or the operation is not allowed ({@link IllegalArgumentException}),
     * a specific error message is shown and the window stays open so the data can be corrected.
     */
    @FXML
    public void handleSave() {
        String firstName = txtFirstName.getText();
        String lastName = txtLastName.getText();
        String email = txtEmail.getText();
        Stage owner = (Stage) txtEmail.getScene().getWindow();

        try {
            if (user == null) {
                service.addUser(firstName, lastName, email);
            } else {
                service.updateUser(user.getId(), firstName, lastName, email);
            }
            owner.close();

        } catch (ValidationException e) {
            MessageAlert.showErrorMessage(owner, "Date invalide: " + e.getMessage());
        } catch (RepositoryException e) {
            MessageAlert.showErrorMessage(owner, "Eroare la baza de date: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            MessageAlert.showErrorMessage(owner, "Operatie invalida: " + e.getMessage());
        }

    }

    /**
     * Closes the window without saving.
     */
    @FXML
    public void handleCancel() {
        Stage owner = (Stage) txtEmail.getScene().getWindow();
        owner.close();
    }
}
