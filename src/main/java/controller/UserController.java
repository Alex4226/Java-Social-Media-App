package controller;

import domain.CererePrietenie;
import domain.Message;
import domain.User;
import domain.validators.ValidationException;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import repository.exceptions.RepositoryException;
import service.FriendRequestService;
import service.MessageService;
import service.SocialNetworkService;
import util.paging.Page;
import util.paging.Pageable;
import utils.events.FriendRequestEvent;
import utils.events.MessageEvent;
import utils.observer.Observer;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * Controller of the window of a logged-in user ({@code user-view.fxml}).
 * <p>
 * Unlike the administration window, the user is fixed: it is the user who logged in,
 * given once in {@link #setData(User, SocialNetworkService, FriendRequestService, MessageService, int)}.
 * The window shows the user's friends one page at a time, the friend requests the user
 * received, a form for sending a new request and the chat with the friend selected in the friends table.
 */
public class UserController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM HH:mm");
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
    private Label lblNewRequests;

    @FXML
    private TextField txtSearchReceiver;
    @FXML
    private ComboBox<User> comboReceiver;
    @FXML
    private Button btnSend;

    @FXML
    private Label lblChatWith;
    @FXML
    private ListView<Message> listMessages;
    @FXML
    private HBox boxSend;
    @FXML
    private TextField txtMessage;

    private User user;
    private SocialNetworkService service;
    private FriendRequestService requestService;
    private MessageService messageService;
    private int pageSize;

    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int friendsPage = 0;
    private int friendsTotalPages = 1;

    private final ObservableList<CererePrietenie> requestModel = FXCollections.observableArrayList();
    private final ObservableList<User> receiverModel = FXCollections.observableArrayList();

    private final ObservableList<Message> messageModel = FXCollections.observableArrayList();
    /** The friend whose conversation is shown in the chat, or {@code null} before one is selected. */
    private User chatFriend;
    /** The number of requests received since the user last looked at the requests table. */
    private int newRequests = 0;

    /*
     * The observers are kept in fields, so that exactly the same objects can be removed
     * from the services when the window closes (a new lambda would not be found by removeObserver).
     */
    private final Observer<MessageEvent> messageObserver = this::handleMessageEvent;
    private final Observer<FriendRequestEvent> requestObserver = this::handleRequestEvent;

    /**
     * Creates the controller. It is called by the {@code FXMLLoader}; the data is given
     * afterwards with {@link #setData(User, SocialNetworkService, FriendRequestService, MessageService, int)}.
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
        // Looking at the requests (clicking the table) clears the "new requests" indicator
        tableRequests.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (isFocused) {
                newRequests = 0;
                updateNewRequestsLabel();
            }
        });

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

        listMessages.setItems(messageModel);
        listMessages.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Message message, boolean empty) {
                super.updateItem(message, empty);
                setText(empty || message == null ? null : formatMessage(message));
            }
        });
        // Changing the page of friends clears the selection (null): the open conversation stays
        tableFriends.getSelectionModel().selectedItemProperty().addListener((obs, oldFriend, newFriend) -> {
            if (newFriend != null) {
                chatFriend = newFriend;
                runSafely(this::loadConversation);
            }
        });
    }

    /**
     * Gives the controller the logged-in user and the services, loads the first page
     * of friends and the received requests, and registers the window as an observer
     * of the message service and of the friend request service.
     *
     * @param user           the logged-in user, owner of this window
     * @param service        the social network service (users and friendships)
     * @param requestService the friend request service
     * @param messageService the chat service
     * @param pageSize       the number of friends shown on one page
     */
    public void setData(User user, SocialNetworkService service, FriendRequestService requestService,
                        MessageService messageService, int pageSize) {
        this.user = user;
        this.service = service;
        this.requestService = requestService;
        this.messageService = messageService;
        this.pageSize = pageSize;
        lblUser.setText(user.getFirstName() + " " + user.getLastName());
        runSafely(() -> {
            loadFriends();
            loadRequests();
        });
        messageService.addObserver(messageObserver);
        requestService.addObserver(requestObserver);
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
     * Accepts the selected friend request. The friends and the requests are reloaded by
     * {@link #handleRequestEvent(FriendRequestEvent)}, which also updates the window of the sender.
     */
    @FXML
    private void handleAccept() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> {
            requestService.acceptRequest(request.getId(), user.getId());
            // PAS 8a - DE SCRIS: sterge cele 2 reincarcari de mai jos (le face acum observerul, PAS 7)
            loadFriends();
            loadRequests();
        });
    }

    /**
     * Rejects the selected friend request. The requests are reloaded by
     * {@link #handleRequestEvent(FriendRequestEvent)}.
     */
    @FXML
    private void handleReject() {
        CererePrietenie request = tableRequests.getSelectionModel().getSelectedItem();
        runSafely(() -> {
            requestService.rejectRequest(request.getId(), user.getId());
            // PAS 8b - DE SCRIS: sterge reincarcarea de mai jos (o face acum observerul, PAS 7)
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
     * Shows the conversation between the user and {@link #chatFriend}, read with a single query,
     * oldest message first, and enables the message field.
     */
    private void loadConversation() {
        lblChatWith.setText("Conversatie cu " + chatFriend.getFirstName() + " " + chatFriend.getLastName());
        messageModel.setAll(messageService.getConversation(user.getId(), chatFriend.getId()));
        boxSend.setDisable(false);
        listMessages.scrollTo(messageModel.size() - 1);
    }

    /**
     * Sends the text from the message field to {@link #chatFriend} and adds the sent message
     * at the end of the conversation, without reading the conversation again.
     * Called by the send button and by Enter in the message field.
     */
    @FXML
    private void handleSendMessage() {
        runSafely(() -> {
            Message sent = messageService.sendMessage(user, List.of(chatFriend), txtMessage.getText(), null);
            messageModel.add(sent);
            txtMessage.clear();
            listMessages.scrollTo(sent);
        });
    }

    /**
     * Observer of the message service. Adds to the open conversation a message received
     * from the friend of that conversation, without reading the conversation again.
     * <p>
     * It is called on the thread that sent the message (later, a thread of the executor),
     * so everything, including the checks that read {@link #chatFriend}, runs in {@link Platform#runLater}.
     *
     * @param event the sent message
     */
    private void handleMessageEvent(MessageEvent event) {
        Message message = event.getMessage();
        Platform.runLater(() -> {
            // PAS 6 - DE SCRIS (aici, in interiorul lui runLater), in ordine:
            //   a) daca expeditorul (message.getFrom()) este chiar user -> return;
            //      (expeditorul si-a adaugat deja mesajul in handleSendMessage; altfel ar aparea de 2 ori)
            //   b) daca lista de destinatari (message.getTo()) NU contine user -> return;   (nu e pentru mine)
            //   c) daca chatFriend este null SAU expeditorul nu este chatFriend -> return;
            //      (e pentru mine, dar din alta conversatie: il vad cand deschid conversatia aceea)
            //   d) altfel: messageModel.add(message) si listMessages.scrollTo(message)
            // Userii se compara cu equals (User.equals compara id-urile), nu cu ==.
        });
    }

    /**
     * Observer of the friend request service. Reacts only to the requests of this user:
     * a request received by the user, or a request sent by the user that was accepted.
     * <p>
     * Like {@link #handleMessageEvent(MessageEvent)}, the window is changed only in {@link Platform#runLater}.
     *
     * @param event what happened to which request
     */
    private void handleRequestEvent(FriendRequestEvent event) {
        CererePrietenie request = event.getRequest();
        Platform.runLater(() -> runSafely(() -> {
            // PAS 7 - DE SCRIS: un switch cu sageti pe event.getType() (ca typeText din RaportController):
            //   case NEW      -> daca request.getToId() este id-ul lui user:
            //                    newRequests++, updateNewRequestsLabel(), loadRequests()
            //   case ACCEPTED -> daca request.getFromId() este id-ul lui user: loadFriends()
            //                    (am un prieten nou; se reincarca DOAR pagina curenta)
            //                    daca request.getToId() este id-ul lui user: loadFriends() si loadRequests()
            //                    (eu am acceptat, din fereastra asta)
            //   case REJECTED -> daca request.getToId() este id-ul lui user: loadRequests()
            // Id-urile sunt Long: le compari cu equals, NU cu == (== compara obiectele, nu valorile).
            // Fiecare case cu mai multe instructiuni intre acolade: case NEW -> { ... }
        }));
    }

    /**
     * Shows "Cereri noi (n)" next to the requests title, or nothing when there are no new requests.
     */
    private void updateNewRequestsLabel() {
        lblNewRequests.setText(newRequests == 0 ? "" : "Cereri noi (" + newRequests + ")");
    }

    /**
     * Formats a message for the chat list: the sender's first name, the time and the text,
     * preceded by the replied message on its own line for a reply.
     *
     * @param message the message to show
     * @return the text of the list cell
     */
    private String formatMessage(Message message) {
        String line = message.getFrom().getFirstName() + " (" + message.getDate().format(TIME_FORMAT) + "): " + message.getText();
        if (message.getReply() != null) {
            line = "Re: " + message.getReply().getText() + "\n" + line;
        }
        return line;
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
