package controller;

import domain.CererePrietenie;
import domain.User;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Modality;
import javafx.stage.Stage;
import service.FriendRequestService;
import service.SocialNetworkService;
import util.paging.Page;
import util.paging.Pageable;
import utils.events.EntityChangeEvent;
import utils.observer.Observer;

import java.io.IOException;
import java.time.LocalDateTime;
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
    private Button btnEdit;
    @FXML
    private Button btnDelete;
    @FXML
    private Button btnPrev;
    @FXML
    private Button btnNext;
    @FXML
    private Label lblPage;

    @FXML
    private TableView<User> tableFriends;
    @FXML
    private TableColumn<User, String> colFriendFirstName;
    @FXML
    private TableColumn<User, String> colFriendLastName;
    @FXML
    private TableColumn<User, String> colFriendEmail;

    @FXML
    private Button btnFriendsPrev;
    @FXML
    private Button btnFriendsNext;
    @FXML
    private Button btnAccept;
    @FXML
    private Button btnReject;
    @FXML
    private Button btnSend;

    @FXML
    private Label lblCurrentUser;
    @FXML
    private Label lblFriendsPage;

    @FXML
    private TableView<CererePrietenie> tableRequests;
    @FXML
    private TableColumn<CererePrietenie, String> colRequestFrom;
    @FXML
    private TableColumn<CererePrietenie, LocalDateTime> colRequestDate;
    @FXML
    private ComboBox<User> comboReceiver;

    private User currentUser;
    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int friendsPage = 0;
    private int friendsTotalPages;

    private int pageSize;
    private int currentPage = 0;
    private int totalPages;

    private FriendRequestService requestService;

    private SocialNetworkService service;
    private final ObservableList<User> model = FXCollections.observableArrayList();

    /**
     * Configures the table columns, binds the table to the model list
     * and disables the edit and delete buttons while no user is selected.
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

        btnEdit.disableProperty().bind(
                tableUsers.getSelectionModel().selectedItemProperty().isNull());

        colFriendFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colFriendLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colFriendEmail.setCellValueFactory(new PropertyValueFactory<>("email"));

        tableFriends.setItems(friendsModel);


        tableUsers.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldUser, newUser) -> {
                    User u = tableUsers.getSelectionModel().getSelectedItem();
                    currentUser = u;
                    friendsPage = 0;
                    reloadCurrentUserData();
                });
    }

    /**
     * Sets the friend request service and registers an observer on it, so the data of the
     * current user (friends and received requests) is reloaded after every change to the requests.
     * <p>
     * The observer is a lambda because this class already implements
     * {@code Observer<EntityChangeEvent<User>>}; because of type erasure it cannot also implement
     * {@code Observer<EntityChangeEvent<CererePrietenie>>}.
     *
     * @param requestService the friend request service
     */
    public void setRequestService(FriendRequestService requestService) {
        this.requestService = requestService;
        requestService.addObserver( event -> reloadCurrentUserData() );
    }

    /**
     * Reloads the friends and the received pending requests of the user selected in the table.
     */
    private void reloadCurrentUserData() {
        User currUser = tableUsers.getSelectionModel().getSelectedItem();
        if (currUser == null) {
            lblCurrentUser.setText("Selecteaza un utilizator");
        } else {
            lblCurrentUser.setText(currUser.getFirstName() + " " + currUser.getLastName());
        }

        loadFriends();
    }

    private void loadFriends() {
        if (currentUser == null) {
            friendsModel.clear();
            lblFriendsPage.setText("Pagina 1 din 1");
            btnFriendsNext.setDisable(true);
            btnFriendsPrev.setDisable(true);
            return;
        }

        Page<User> page = service.getFriendsOnPage(currentUser.getId(), new Pageable(friendsPage, pageSize));
        int total = page.getTotalNumberOfElements();
        this.friendsTotalPages = Math.max(1, (total + pageSize - 1) / pageSize);
        if (friendsPage >= friendsTotalPages) {
            friendsPage = friendsTotalPages - 1;
            page = service.getFriendsOnPage(currentUser.getId(), new Pageable(friendsPage, pageSize));
        }

        friendsModel.setAll(StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList());

        lblFriendsPage.setText("Pagina " + (friendsPage + 1) + " din " + friendsTotalPages);

        btnFriendsPrev.setDisable(friendsPage == 0);

        btnFriendsNext.setDisable(friendsPage == friendsTotalPages - 1);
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

    /**
     * Deletes the selected user after the user confirms the deletion.
     * <p>
     * The table is not reloaded here: the service notifies this controller,
     * which reloads the current page in {@link #update(EntityChangeEvent)}.
     * An error message is shown if the user no longer exists.
     */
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

    /**
     * Opens the user form ({@code user-form.fxml}) in a modal window and waits until it is closed.
     * <p>
     * The form adds a new user when {@code user} is {@code null} and edits {@code user} otherwise.
     * The table is refreshed by the service notification, not by this method.
     *
     * @param user the user to edit, or {@code null} to add a new user
     */
    private void showUserForm(User user) {
        Stage stage = new Stage();
        Stage owner = (Stage) tableUsers.getScene().getWindow();
        try {
            FXMLLoader loader = new FXMLLoader(MainController.class.getResource("/views/user-form.fxml"));
            loader.load();
            stage.setTitle(user == null ? "Adauga utilizator" : "Editeaza utilizator");
            stage.setScene(new Scene(loader.getRoot()));
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner(owner);

            UserFormController ctrl = loader.getController();
            ctrl.setService(service, user);

            stage.showAndWait();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(owner, e.getMessage());
        }
    }

    /**
     * Opens the form for adding a new user.
     */
    @FXML
    public void handleAdd() { showUserForm(null); }

    /**
     * Opens the form for editing the selected user.
     */
    @FXML
    public void handleEdit() { showUserForm(tableUsers.getSelectionModel().getSelectedItem()); }

    @FXML
    private void handleFriendsPrev() {
        if (friendsPage > 0) {
            friendsPage--;
        }
        loadFriends();
    }

    @FXML
    private void handleFriendsNext() {
        if (friendsTotalPages - 1 > friendsPage) {
            friendsPage++;
        }
        loadFriends();
    }

    @FXML
    private void handleAccept() {}

    @FXML
    private void handleReject() {}

    @FXML
    private void handleSendRequest() {}
}
