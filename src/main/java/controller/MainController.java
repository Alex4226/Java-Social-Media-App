package controller;

import domain.CererePrietenie;
import domain.User;
import domain.validators.ValidationException;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import repository.exceptions.RepositoryException;
import service.FriendRequestService;
import service.RaportService;
import service.SocialNetworkService;
import util.paging.Page;
import util.paging.Pageable;
import utils.events.EntityChangeEvent;
import utils.observer.Observer;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Controller of the main window ({@code main-view.fxml}).
 * <p>
 * Shows the users in a table and observes the {@link SocialNetworkService},
 * so the table is reloaded every time a user is added, removed or updated.
 * <p>
 * The user selected in the table is the current user. For the current user the right panel shows
 * the friends (paginated) and the received pending friend requests, which can be accepted or rejected,
 * and lets the current user send a friend request to another user. The controller also observes the
 * {@link FriendRequestService}, so this panel is reloaded every time a request is sent or answered.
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
    private TextField txtSearchUsers;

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
    private Button btnReports;

    @FXML
    private Label lblCurrentUser;
    @FXML
    private Label lblFriendsPage;

    @FXML
    private TableView<CererePrietenie> tableRequests;
    @FXML
    private TableColumn<CererePrietenie, String> colRequestFrom;
    @FXML
    private TableColumn<CererePrietenie, String> colRequestDate;
    @FXML
    private ComboBox<User> comboReceiver;

    @FXML
    private TextField txtSearchReceiver;

    private User currentUser;
    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int friendsPage = 0;
    private int friendsTotalPages;

    private final ObservableList<CererePrietenie> requestModel = FXCollections.observableArrayList();
    private final ObservableList<User> receiverModel = FXCollections.observableArrayList();

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private int pageSize;
    private int currentPage = 0;
    private static final int SEARCH_LIMIT = 20;
    /** The text of the current users search; empty when the table shows the pages of all users. */
    private String userSearch = "";
    private int totalPages;

    private FriendRequestService requestService;

    private RaportService raportService;

    private SocialNetworkService service;
    private final ObservableList<User> model = FXCollections.observableArrayList();

    /**
     * Creates the controller. It is called by the FXML loader; the services are given
     * afterwards with {@link #setService(SocialNetworkService, int)} and the other setters.
     */
    public MainController() {
    }

    /**
     * Configures the columns of the three tables and the receiver combo box, binds them to their
     * model lists, disables the buttons that need a selection while nothing is selected and
     * listens to the selection of the users table, which gives the current user.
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

        btnReports.disableProperty().bind(
                tableUsers.getSelectionModel().selectedItemProperty().isNull());

        colFriendFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colFriendLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colFriendEmail.setCellValueFactory(new PropertyValueFactory<>("email"));

        tableFriends.setItems(friendsModel);

        tableRequests.setItems(requestModel);

        btnAccept.disableProperty().bind(
                tableRequests.getSelectionModel().selectedItemProperty().isNull());
        btnReject.disableProperty().bind(
                tableRequests.getSelectionModel().selectedItemProperty().isNull());
        colRequestDate.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDate().format(DATE_FORMAT)));
        colRequestFrom.setCellValueFactory(cellData -> {
            CererePrietenie request = cellData.getValue();
            String name = service.findUser(request.getFromId())
                    .map(u -> u.getFirstName() + " " + u.getLastName())
                    .orElse("?");
            return new SimpleStringProperty(name);
        });


        comboReceiver.setItems(receiverModel);
        comboReceiver.setConverter(new StringConverter<>() {
            @Override
            public String toString(User user) {
                return user == null ? "" : user.getFirstName() + " " + user.getLastName() + " (id " + user.getId() + ")";
            }

            @Override
            public User fromString(String text) {
                return null; // the combo box is not editable, so text is never converted back
            }
        });
        btnSend.disableProperty().bind(comboReceiver.valueProperty().isNull());

        tableUsers.getSelectionModel().selectedItemProperty().addListener(
                (observable, oldUser, newUser) -> {
                    currentUser = newUser;
                    friendsPage = 0;
                    reloadCurrentUserData();
                });
    }

    /**
     * Sets the friend request service and registers an observer on it, so the data of the
     * current user (friends and received requests) is reloaded after every change to the requests.
     * <p>
     * The observer is a lambda because this class already implements
     * {@code Observer<EntityChangeEvent<User>>}; a class cannot implement the same generic interface
     * twice, so it cannot also implement {@code Observer<FriendRequestEvent>}.
     *
     * @param requestService the friend request service
     */
    public void setRequestService(FriendRequestService requestService) {
        this.requestService = requestService;
        requestService.addObserver( event -> reloadCurrentUserData() );
    }

    /**
     * Sets the service that computes the reports (R1 - R4) shown in the reports window.
     *
     * @param raportService the report service
     */
    public void setRaportService(RaportService raportService) {
        this.raportService = raportService;
    }

    /**
     * Reloads the data of the current user: the name label, the friends, the received pending
     * requests and the list of possible receivers for a new request.
     * <p>
     * Called when the selection in the users table changes and after every change to the requests.
     */
    private void reloadCurrentUserData() {
        if (currentUser == null) {
            lblCurrentUser.setText("Selecteaza un utilizator");
        } else {
            lblCurrentUser.setText(currentUser.getFirstName() + " " + currentUser.getLastName());
        }

        runSafely(() -> {
            loadFriends();
            loadRequests();
            loadReceivers();
        });
    }

    /**
     * Loads the pending friend requests received by the current user into the requests table.
     * If no user is selected, the table is cleared.
     */
    private void loadRequests() {
        if (currentUser == null) {
            requestModel.clear();
            return;
        }
        requestModel.setAll(requestService.getPendingRequestsFor(currentUser.getId()));
    }

    /**
     * Resets the receiver search: clears the search field, the combo box and its selection,
     * which also disables the send button.
     * <p>
     * No users are loaded here: with hundreds of thousands of users the list is filled only
     * by a search ({@link #handleSearchReceivers()}).
     */
    private void loadReceivers() {
        comboReceiver.setValue(null);
        receiverModel.clear();
        txtSearchReceiver.clear();
    }

    /**
     * Loads the current page of friends of the current user into the friends table.
     * <p>
     * If no user is selected, the table is cleared and both navigation buttons are disabled.
     * Otherwise the number of pages is recomputed; if the current page no longer exists,
     * moves to the last existing page. Also updates the page label and the navigation buttons.
     */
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
        runSafely(this::initModel);
    }

    /**
     * Loads the users shown by the table: the search results if a search is active,
     * otherwise the current page of all the users.
     * <p>
     * For the pages, recomputes the number of pages; if the current page no longer exists (for example
     * after the last user of the last page was deleted), moves to the last existing page.
     * Also updates the page label and enables or disables the navigation buttons.
     */
    private void initModel() {
        if (!userSearch.isEmpty()) {
            loadSearchResults();
            return;
        }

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
     * Loads the results of the current users search into the table.
     * <p>
     * A text made only of digits is an id: the table shows that user, if it exists.
     * Any other text is the beginning of a full name: the table shows at most {@value #SEARCH_LIMIT}
     * users whose name starts with it. The navigation buttons are disabled while a search is shown.
     */
    private void loadSearchResults() {
        List<User> found;
        if (userSearch.matches("\\d{1,18}")) {
            found = service.findUser(Long.parseLong(userSearch)).stream().toList();
        } else {
            found = service.searchUsers(userSearch, SEARCH_LIMIT);
        }

        model.setAll(found);
        lblPage.setText("Rezultatele cautarii: " + found.size());
        btnPrev.setDisable(true);
        btnNext.setDisable(true);
    }

    /**
     * Starts a users search with the text from the search field (when Enter is pressed in it).
     * An empty field ends the search, and the table shows again the page of all users it showed before.
     */
    @FXML
    private void handleSearchUsers() {
        userSearch = txtSearchUsers.getText() == null ? "" : txtSearchUsers.getText().trim();
        runSafely(this::initModel);
    }

    /**
     * Deletes the selected user after the user confirms the deletion.
     * <p>
     * The table is not reloaded here: the service notifies this controller,
     * which reloads the current page in {@link #update(EntityChangeEvent)}.
     * Errors are shown with {@link #runSafely(Runnable)}.
     */
    @FXML
    private void handleDelete() {
        User toDelete = tableUsers.getSelectionModel().getSelectedItem();

        Stage owner = (Stage) tableUsers.getScene().getWindow();

        boolean rez = MessageAlert.showConfirmation(owner, "Sterge utilizator", "Stergi utilizatorul " + toDelete.getFirstName() + " " + toDelete.getLastName() + "?");

        if (rez) {
            runSafely(() -> service.removeUser(toDelete.getId()));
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
        runSafely(this::initModel);
    }

    /**
     * Shows the next page of users, if there is one.
     */
    @FXML
    private void handleNext() {
        if (currentPage < totalPages - 1) {
            currentPage++;
        }
        runSafely(this::initModel);
    }

    /**
     * Called by the service after a change to the users; reloads the users table and the list of
     * possible receivers (a user may have been added, renamed or deleted).
     *
     * @param event the event describing the change
     */
    @Override
    public void update(EntityChangeEvent<User> event) {
        runSafely(() -> {
            initModel();
            loadReceivers();
        });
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
     * Opens the reports window ({@code raport-view.fxml}) for the current user in a modal window
     * and waits until it is closed.
     * <p>
     * The current user is fixed when the window is opened: the reports window does not follow
     * later changes of the selection in the users table. The button that calls this method is
     * disabled while no user is selected.
     */
    @FXML
    private void handleOpenReports() {
        Stage owner = getOwner();
        try {
            FXMLLoader loader = new FXMLLoader(MainController.class.getResource("/views/raport-view.fxml"));
            Scene scene = new Scene(loader.load());
            RaportController ctrl = loader.getController();
            ctrl.setData(raportService, currentUser);

            Stage stage = new Stage();
            stage.setTitle("Rapoarte - " + currentUser.getFirstName() + " " + currentUser.getLastName());
            stage.setScene(scene);
            stage.initModality(Modality.WINDOW_MODAL);
            stage.initOwner(owner);
            stage.showAndWait();
        } catch (IOException e) {
            MessageAlert.showErrorMessage(owner, "Fereastra de rapoarte nu a putut fi deschisa: " + e.getMessage());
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

    /**
     * Shows the previous page of friends of the current user, if there is one.
     */
    @FXML
    private void handleFriendsPrev() {
        if (friendsPage > 0) {
            friendsPage--;
        }
        runSafely(this::loadFriends);
    }

    /**
     * Shows the next page of friends of the current user, if there is one.
     */
    @FXML
    private void handleFriendsNext() {
        if (friendsTotalPages - 1 > friendsPage) {
            friendsPage++;
        }
        runSafely(this::loadFriends);
    }

    /**
     * Accepts the selected friend request in the name of the current user.
     * <p>
     * Nothing is reloaded here: the request service notifies an {@code UPDATE} event and the
     * observer registered in {@link #setRequestService(FriendRequestService)} reloads the friends
     * and the requests of the current user.
     */
    @FXML
    private void handleAccept() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> requestService.acceptRequest(request.getId(), currentUser.getId()));
    }

    /**
     * Rejects the selected friend request in the name of the current user.
     * The requests table is reloaded by the request service notification.
     */
    @FXML
    private void handleReject() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> requestService.rejectRequest(request.getId(), currentUser.getId()));
    }

    /**
     * Sends a friend request from the current user to the user chosen in the combo box
     * and confirms it with an information message. If the service refuses the request
     * (already friends, a pending request in either direction), its message is shown instead.
     */
    @FXML
    private void handleSendRequest() {
        User receiver = comboReceiver.getValue();
        runSafely(() -> {
            requestService.sendRequest(currentUser.getId(), receiver.getId());
            MessageAlert.showMessage(getOwner(), Alert.AlertType.INFORMATION, "Cerere trimisa",
                    "Cererea catre " + receiver.getFirstName() + " " + receiver.getLastName() + " a fost trimisa.");
        });
    }

    /**
     * Searches the possible receivers by the beginning of their full name (when Enter is pressed
     * in the search field) and shows at most 20 of them in the combo box, without the current user.
     * <p>
     * Friends and users with a pending request are kept in the list on purpose:
     * the service refuses such requests and the GUI shows its message.
     * If nothing is found, an information message is shown.
     */
    @FXML
    private void handleSearchReceivers() {
        if (currentUser == null) {
            return;
        }

        runSafely(() -> {
            receiverModel.setAll(service.searchUsers(txtSearchReceiver.getText(), 20).stream().filter((user) -> !currentUser.equals(user)).toList());
            comboReceiver.show();
            if (receiverModel.isEmpty()) {
                MessageAlert.showMessage(getOwner(), Alert.AlertType.INFORMATION, "Rezultat cautare", "Niciun utilizator gasit");
            }
        });
    }

    /**
     * Runs an action and shows a specific error message for each kind of exception it can throw:
     * invalid data, a database error or an operation that is not allowed.
     * No stack trace is printed and other exceptions are not caught.
     *
     * @param action the action to run, usually a call to a service
     */
    private void runSafely(Runnable action) {
        try {
            action.run();
        } catch (ValidationException e) {
            MessageAlert.showErrorMessage(getOwner(), "Date invalide: " + e.getMessage());
        } catch (RepositoryException e) {
            MessageAlert.showErrorMessage(getOwner(), "Eroare la baza de date: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            MessageAlert.showErrorMessage(getOwner(), "Operatie invalida: " + e.getMessage());
        }
    }

    /**
     * Returns the main window, used as the owner of the dialogs.
     *
     * @return the main window, or {@code null} if it is not shown yet
     */
    private Stage getOwner() {
        if (tableUsers.getScene() == null) {
            return null;
        }
        return (Stage) tableUsers.getScene().getWindow();
    }
}
