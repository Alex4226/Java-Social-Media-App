package controller;

import domain.User;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import service.SocialNetworkService;
import utils.events.EntityChangeEvent;
import utils.observer.Observer;

import java.util.stream.StreamSupport;

/**
 * Controller of the main window ({@code main-view.fxml}).
 * <p>
 * Shows the users in a table and observes the {@link SocialNetworkService},
 * so the table is reloaded every time a user is added, removed or updated.
 */
public class MainController implements Observer<EntityChangeEvent<User>> {
    @FXML
    private TableView<User> tableUsers;
    @FXML
    private TableColumn<User, Long> colId;
    @FXML
    private TableColumn<User, String> colFirstName, colLastName, colEmail;

    private SocialNetworkService service;
    private final ObservableList<User> model = FXCollections.observableArrayList();

    /**
     * Configures the table columns and binds the table to the model list.
     * <p>
     * Called by the {@code FXMLLoader} after the {@code @FXML} fields are injected,
     * before {@link #setService(SocialNetworkService)}, so the service must not be used here.
     */
    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));

        tableUsers.setItems(model);
    }

    /**
     * Sets the service used by this controller, registers the controller as its observer
     * and loads the users into the table.
     *
     * @param service the social network service
     */
    public void setService(SocialNetworkService service) {
        this.service = service;
        service.addObserver(this);
        initModel();
    }

    /**
     * Reloads all users from the service into the model list shown by the table.
     */
    private void initModel() {
        Iterable<User> it = service.getAllUsers();

        model.setAll(StreamSupport.stream(it.spliterator(), false).toList());
    }

    /**
     * Called by the service after a change to the users; reloads the table.
     *
     * @param event the event describing the change
     */
    @Override
    public void update(EntityChangeEvent<User> event) {
        initModel();
    }
}
