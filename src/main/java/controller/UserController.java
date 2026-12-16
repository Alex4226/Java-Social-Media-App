package controller;

import domain.CererePrietenie;
import domain.User;
import domain.validators.ValidationException;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import repository.exceptions.RepositoryException;
import service.FriendRequestService;
import service.SocialNetworkService;
import util.paging.Page;
import util.paging.Pageable;

import java.time.format.DateTimeFormatter;
import java.util.stream.StreamSupport;

/**
 * Controller of the window of a logged-in user ({@code user-view.fxml}).
 * <p>
 * Unlike the administration window, the user is fixed: it is the user who logged in,
 * given once in {@link #setData(User, SocialNetworkService, FriendRequestService, int)}.
 * The window shows the user's friends one page at a time, the friend requests the user
 * received, a form for sending a new request and, from the next steps on, the chat.
 */
public class UserController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final int SEARCH_LIMIT = 20;

    @FXML
    private Label lblUser;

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
    private Label lblFriendsPage;

    @FXML
    private TableView<CererePrietenie> tableRequests;
    @FXML
    private TableColumn<CererePrietenie, String> colRequestFrom;
    @FXML
    private TableColumn<CererePrietenie, String> colRequestDate;
    @FXML
    private Button btnAccept;
    @FXML
    private Button btnReject;

    @FXML
    private TextField txtSearchReceiver;
    @FXML
    private ComboBox<User> comboReceiver;
    @FXML
    private Button btnSend;

    private User user;
    private SocialNetworkService service;
    private FriendRequestService requestService;
    private int pageSize;

    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int friendsPage = 0;
    private int friendsTotalPages = 1;

    private final ObservableList<CererePrietenie> requestModel = FXCollections.observableArrayList();
    private final ObservableList<User> receiverModel = FXCollections.observableArrayList();

    /**
     * Creates the controller. It is called by the {@code FXMLLoader}; the data is given
     * afterwards with {@link #setData(User, SocialNetworkService, FriendRequestService, int)}.
     */
    public UserController() {
    }

    /**
     * Configures the columns of the tables and the receiver combo box, binds them to their
     * model lists and disables the buttons that need a selection while nothing is selected.
     * <p>
     * Called by the {@code FXMLLoader} before {@code setData}, so the services must not be
     * used here (except inside the cell factories, which run later).
     */
    @FXML
    public void initialize() {
        colFriendFirstName.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        colFriendLastName.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        colFriendEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        tableFriends.setItems(friendsModel);

        colRequestDate.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDate().format(DATE_FORMAT)));
        colRequestFrom.setCellValueFactory(cellData -> {
            CererePrietenie request = cellData.getValue();
            String name = service.findUser(request.getFromId())
                    .map(u -> u.getFirstName() + " " + u.getLastName())
                    .orElse("?");
            return new SimpleStringProperty(name);
        });
        tableRequests.setItems(requestModel);
        btnAccept.disableProperty().bind(tableRequests.getSelectionModel().selectedItemProperty().isNull());
        btnReject.disableProperty().bind(tableRequests.getSelectionModel().selectedItemProperty().isNull());

        comboReceiver.setItems(receiverModel);
        comboReceiver.setConverter(new StringConverter<>() {
            @Override
            public String toString(User u) {
                return u == null ? "" : u.getFirstName() + " " + u.getLastName() + " (id " + u.getId() + ")";
            }

            @Override
            public User fromString(String text) {
                return null; // the combo box is not editable, so text is never converted back
            }
        });
        btnSend.disableProperty().bind(comboReceiver.valueProperty().isNull());
    }

    /**
     * Gives the controller the logged-in user and the services, then loads the first page
     * of friends and the received requests.
     *
     * @param user           the logged-in user, owner of this window
     * @param service        the social network service (users and friendships)
     * @param requestService the friend request service
     * @param pageSize       the number of friends shown on one page
     */
    public void setData(User user, SocialNetworkService service, FriendRequestService requestService, int pageSize) {
        this.user = user;
        this.service = service;
        this.requestService = requestService;
        this.pageSize = pageSize;
        lblUser.setText(user.getFirstName() + " " + user.getLastName());
        runSafely(() -> {
            loadFriends();
            loadRequests();
        });
    }

    /**
     * Loads the current page of friends of the user into the friends table, through
     * {@link SocialNetworkService#getFriendsOnPage(Long, Pageable)} (one query per page).
     * <p>
     * The number of pages is recomputed every time; if the current page no longer exists,
     * moves to the last existing page. Also updates the page label and the navigation buttons.
     */
    private void loadFriends() {
        Page<User> page = service.getFriendsOnPage(user.getId(), new Pageable(friendsPage, pageSize));
        int total = page.getTotalNumberOfElements();
        this.friendsTotalPages = Math.max(1, (total + pageSize - 1) / pageSize);
        if (friendsPage >= friendsTotalPages) {
            friendsPage = friendsTotalPages - 1;
            page = service.getFriendsOnPage(user.getId(), new Pageable(friendsPage, pageSize));
        }

        friendsModel.setAll(StreamSupport.stream(page.getElementsOnPage().spliterator(), false).toList());
        lblFriendsPage.setText("Pagina " + (friendsPage + 1) + " din " + friendsTotalPages);
        btnFriendsPrev.setDisable(friendsPage == 0);
        btnFriendsNext.setDisable(friendsPage == friendsTotalPages - 1);
    }

    /**
     * Loads the pending friend requests received by the user into the requests table.
     */
    private void loadRequests() {
        requestModel.setAll(requestService.getPendingRequestsFor(user.getId()));
    }

    /**
     * Shows the previous page of friends, if there is one.
     */
    @FXML
    private void handleFriendsPrev() {
        if (friendsPage > 0) {
            friendsPage--;
        }
        runSafely(this::loadFriends);
    }

    /**
     * Shows the next page of friends, if there is one.
     */
    @FXML
    private void handleFriendsNext() {
        if (friendsPage < friendsTotalPages - 1) {
            friendsPage++;
        }
        runSafely(this::loadFriends);
    }

    /**
     * Accepts the selected friend request and reloads the friends and the requests of the user.
     * <p>
     * For now the window reloads itself; in step 3 the reload moves to an observer,
     * so that the window of the sender is updated too.
     */
    @FXML
    private void handleAccept() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> {
            requestService.acceptRequest(request.getId(), user.getId());
            loadFriends();
            loadRequests();
        });
    }

    /**
     * Rejects the selected friend request and reloads the requests of the user.
     */
    @FXML
    private void handleReject() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> {
            requestService.rejectRequest(request.getId(), user.getId());
            loadRequests();
        });
    }

    /**
     * Searches the possible receivers by the beginning of their full name (when Enter is pressed
     * in the search field) and shows at most {@value #SEARCH_LIMIT} of them, without the user.
     */
    @FXML
    private void handleSearchReceivers() {
        runSafely(() -> {
            receiverModel.setAll(service.searchUsers(txtSearchReceiver.getText(), SEARCH_LIMIT).stream()
                    .filter(u -> !user.equals(u))
                    .toList());
            comboReceiver.show();
            if (receiverModel.isEmpty()) {
                MessageAlert.showMessage(getOwner(), Alert.AlertType.INFORMATION, "Rezultat cautare", "Niciun utilizator gasit");
            }
        });
    }

    /**
     * Sends a friend request from the user to the user chosen in the combo box and confirms it.
     * If the service refuses the request (already friends, a pending request), its message is shown.
     */
    @FXML
    private void handleSendRequest() {
        User receiver = comboReceiver.getValue();
        runSafely(() -> {
            requestService.sendRequest(user.getId(), receiver.getId());
            MessageAlert.showMessage(getOwner(), Alert.AlertType.INFORMATION, "Cerere trimisa",
                    "Cererea catre " + receiver.getFirstName() + " " + receiver.getLastName() + " a fost trimisa.");
        });
    }

    /**
     * Runs an action and shows a specific error message for each kind of exception it can throw.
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
     * Returns this window, used as the owner of the dialogs.
     *
     * @return the window, or {@code null} if it is not shown yet
     */
    private Stage getOwner() {
        if (tableFriends.getScene() == null) {
            return null;
        }
        return (Stage) tableFriends.getScene().getWindow();
    }
}
