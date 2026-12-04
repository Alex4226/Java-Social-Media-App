package controller;

import domain.User;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import service.SocialNetworkService;
import util.paging.Page;
import util.paging.Pageable;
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

    @FXML
    private Button btnDelete;
    @FXML
    private Button btnPrev;
    @FXML
    private Button btnNext;
    @FXML
    private Label lblPage;

    private int pageSize;
    private int currentPage = 0;
    private int totalPages;

    private SocialNetworkService service;
    private final ObservableList<User> model = FXCollections.observableArrayList();

    /**
     * Configures the table columns and binds the table to the model list.
     * <p>
     * Called by the {@code FXMLLoader} after the {@code @FXML} fields are injected,
     * before {@link #setService(SocialNetworkService, int)}, so the service must not be used here.
     */
    @FXML
    public void initialize() {
        colId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));

        tableUsers.setItems(model);

        btnDelete.disableProperty().bind(
                tableUsers.getSelectionModel().selectedItemProperty().isNull());
    }

    /**
     * Sets the service used by this controller, registers the controller as its observer
     * and loads the first page of users into the table.
     *
     * @param service  the social network service
     * @param pageSize the number of users shown on one page (read from {@code config.properties})
     */
    public void setService(SocialNetworkService service, int pageSize) {
        this.service = service;
        this.pageSize = pageSize;
        service.addObserver(this);
        initModel();
    }

    /**
     * Loads the current page of users from the service into the model list shown by the table.
     * <p>
     * Recomputes the number of pages; if the current page no longer exists (for example after
     * the last user of the last page was deleted), moves to the last existing page.
     * Also updates the page label and enables or disables the navigation buttons.
     */
    private void initModel() {
        Page<User> page = service.getUsersOnPage(new Pageable(this.currentPage, this.pageSize));
        int total = page.getTotalNumberOfElements();
        this.totalPages = Math.max(1, (total + pageSize - 1) / pageSize);
        if (currentPage >= totalPages) {
            currentPage = totalPages - 1;
            page = service.getUsersOnPage(new Pageable(this.currentPage, this.pageSize));
        }

        model.setAll(StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList());

        lblPage.setText("Pagina " + (currentPage + 1) + " din " + totalPages);

        btnPrev.setDisable(currentPage == 0);

        btnNext.setDisable(currentPage == totalPages - 1);
    }

    @FXML
    private void handleDelete() {
        User toDelete = tableUsers.getSelectionModel().getSelectedItem();

        Stage owner = (Stage) tableUsers.getScene().getWindow();

        boolean rez = MessageAlert.showConfirmation(owner, "Sterge utilizator", "Stergi utilizatorul " + toDelete.getFirstName() + " " + toDelete.getLastName() + "?");

        if (rez) {
            try {
                service.removeUser(toDelete.getId());
            } catch (IllegalArgumentException e) {
                MessageAlert.showErrorMessage(owner, e.getMessage());
            }
        }

    }

    /**
     * Shows the previous page of users, if there is one.
     */
    @FXML
    private void handlePrev() {
        if (currentPage > 0) {
            currentPage--;
        }
        initModel();
    }

    /**
     * Shows the next page of users, if there is one.
     */
    @FXML
    private void handleNext() {
        if (currentPage < totalPages - 1) {
            currentPage++;
        }
        initModel();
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
