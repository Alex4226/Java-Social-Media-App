package controller;

import domain.CererePrietenie;
import domain.Message;
import domain.User;
import domain.validators.ValidationException;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.MouseEvent;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Controller of the window of a logged-in user ({@code user-view.fxml}).
 * <p>
 * Unlike the administration window, the user is fixed: it is the user who logged in,
 * given once in {@link #setData(User, SocialNetworkService, FriendRequestService, MessageService, Executor, int)}.
 * The window shows the user's friends one page at a time, the friend requests the user
 * received, a form for sending a new request and the chat with the friend selected in the friends table.
 */
public class UserController {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM HH:mm");
    private static final int SEARCH_LIMIT = 20;
    private static final long SEND_DELAY_MS = 3000;

    @FXML
    private Label lblUser;

    @FXML
    private TableView<User> tableFriends;
    @FXML
    private TableColumn<User, User> colFriendExtra;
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
    private Label lblReply;
    @FXML
    private Button btnCancelReply;
    @FXML
    private Button btnReply;
    @FXML
    private Label lblExtraReceivers;
    @FXML
    private HBox boxSend;
    @FXML
    private TextField txtMessage;

    private User user;
    private SocialNetworkService service;
    private FriendRequestService requestService;
    private MessageService messageService;
    private Executor executor;
    private int pageSize;

    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int friendsPage = 0;
    private int friendsTotalPages = 1;

    private final ObservableList<CererePrietenie> requestModel = FXCollections.observableArrayList();
    private final ObservableList<User> receiverModel = FXCollections.observableArrayList();

    private final ObservableList<Message> messageModel = FXCollections.observableArrayList();
    /** The friend whose conversation is shown in the chat, or {@code null} before one is selected. */
    private User chatFriend;
    /** The message the user is replying to, or {@code null} when writing a new message. */
    private Message replyTo;
    /**
     * The friends ticked in the friends table, who receive the next message besides {@link #chatFriend}.
     * They are kept here and not in the table, because the table holds only the current page.
     */
    private final Set<User> extraReceivers = new LinkedHashSet<>();
    /**
     * The id given to the next message shown before it is saved. These ids are negative, so they
     * never match an id from the database, and unique, because messages are compared by id.
     */
    private long nextTempId = -1;
    /** The temporary ids of the messages that could not be sent. */
    private final Set<Long> failedIds = new HashSet<>();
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
     * afterwards with {@link #setData(User, SocialNetworkService, FriendRequestService, MessageService, Executor, int)}.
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
        colFriendExtra.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(cellData.getValue()));
        colFriendExtra.setCellFactory(column -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();

            {
                checkBox.setOnAction(event -> toggleExtraReceiver(getItem(), checkBox.isSelected()));
            }

            @Override
            protected void updateItem(User friend, boolean empty) {
                super.updateItem(friend, empty);
                if (empty || friend == null) {
                    setGraphic(null);
                    return;
                }
                checkBox.setSelected(extraReceivers.contains(friend));
                // The friend of the open conversation always receives the message; a reply goes only to them
                checkBox.setDisable(chatFriend == null || friend.equals(chatFriend) || replyTo != null);
                setGraphic(checkBox);
            }
        });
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
        // Clicking the requests table clears the "new requests" indicator. The focus is not used for this:
        // the table gets it back every time the window becomes active, before the user sees the indicator
        tableRequests.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> clearNewRequests());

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
        // "Raspunde" is enabled only while a message that can be replied to is selected
        listMessages.getSelectionModel().selectedItemProperty().addListener((obs, oldMessage, newMessage) ->
                btnReply.setDisable(!canReplyTo(newMessage)));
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
     * @param executor       the executor of the application, on which the messages are sent
     * @param pageSize       the number of friends shown on one page
     */
    public void setData(User user, SocialNetworkService service, FriendRequestService requestService,
                        MessageService messageService, Executor executor, int pageSize) {
        this.user = user;
        this.service = service;
        this.requestService = requestService;
        this.messageService = messageService;
        this.executor = executor;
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
     * Stops observing the services. Called when the window closes, so that a closed window
     * no longer receives events and its controller can be freed from memory.
     */
    public void removeObservers() {
        messageService.removeObserver(messageObserver);
        requestService.removeObserver(requestObserver);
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
     * oldest message first, and enables the message field. A reply started in the previous
     * conversation is cancelled and the ticked friends are cleared.
     */
    private void loadConversation() {
        handleCancelReply();
        clearExtraReceivers();

        lblChatWith.setText("Conversatie cu " + chatFriend.getFirstName() + " " + chatFriend.getLastName());
        messageModel.setAll(messageService.getConversation(user.getId(), chatFriend.getId()));
        boxSend.setDisable(false);
        listMessages.scrollTo(messageModel.size() - 1);
    }

    /**
     * Tells whether the user can reply to a message: it must be saved (messages that are being
     * sent have negative ids) and received by the user, not sent by the user.
     * <p>
     * It is used only to enable the reply button; the rule itself is checked in {@link MessageService}.
     *
     * @param message the selected message, or {@code null} if nothing is selected
     * @return {@code true} if the user can reply to it
     */
    private boolean canReplyTo(Message message) {
        if (message == null || message.getId() < 0 || message.getFrom().equals(user)) {
            return false;
        }
        return true;
    }

    /**
     * Starts a reply to the selected message: the message is shown above the message field
     * until the reply is sent or cancelled. A reply goes only to {@link #chatFriend}, because the
     * other friends may not have received the original message, so the ticked friends are cleared.
     */
    @FXML
    private void handleReply() {
        clearExtraReceivers();
        replyTo = listMessages.getSelectionModel().getSelectedItem();
        updateReplyBox();
        txtMessage.requestFocus();
    }

    /**
     * Cancels the current reply, so that the next message is a new one. The written text is kept.
     */
    @FXML
    private void handleCancelReply() {
        replyTo = null;
        updateReplyBox();
    }

    /**
     * Shows which message is being replied to and the cancel button, or hides them
     * when {@link #replyTo} is {@code null}.
     */
    private void updateReplyBox() {
        boolean replying = replyTo != null;
        lblReply.setText(replying
                ? "Raspunzi lui " + replyTo.getFrom().getFirstName() + ": " + replyTo.getText()
                : "");
        btnCancelReply.setVisible(replying);
        tableFriends.refresh(); // the check boxes are disabled during a reply
    }

    /**
     * Adds a friend to the extra receivers of the next message, or removes them.
     * Called when a check box of the friends table is clicked.
     *
     * @param friend   the friend on the row of the check box
     * @param selected {@code true} if the check box is now ticked
     */
    private void toggleExtraReceiver(User friend, boolean selected) {
        if (selected) {
            extraReceivers.add(friend);
        } else {
            extraReceivers.remove(friend);
        }
        updateExtraReceiversLabel();
    }

    /**
     * Unticks all the friends, on every page.
     */
    private void clearExtraReceivers() {
        extraReceivers.clear();
        updateExtraReceiversLabel();
        tableFriends.refresh();
    }

    /**
     * Shows the names of the extra receivers above the message field, or hides the label if there are none.
     */
    private void updateExtraReceiversLabel() {
        String names = extraReceivers.stream()
                .map(friend -> friend.getFirstName() + " " + friend.getLastName())
                .collect(Collectors.joining(", "));
        lblExtraReceivers.setText("Trimiti si catre: " + names);
        lblExtraReceivers.setVisible(!extraReceivers.isEmpty());
        lblExtraReceivers.setManaged(!extraReceivers.isEmpty());
    }

    /**
     * Sends the text from the message field to {@link #chatFriend} and to the ticked friends,
     * as a single message, without blocking the window.
     * <p>
     * The message appears at once in the conversation, with a temporary id and the text "se trimite...".
     * The sending itself runs on the executor; its result is handled by
     * {@link #showSent(Message, Message)} or {@link #showFailed(Message, Throwable)}.
     * Called by the send button and by Enter in the message field.
     */
    @FXML
    private void handleSendMessage() {
        String text = txtMessage.getText();
        if (text.isBlank()) {
            return; // nothing to send; the rule itself is checked in MessageService
        }
        // Copied here, on the JavaFX thread: the receivers and the reply may change while the message is being sent
        List<User> receivers = new ArrayList<>();
        receivers.add(chatFriend);
        receivers.addAll(extraReceivers);
        Message reply = replyTo;
        Message pending = new Message(nextTempId--, user, receivers, text.trim(), LocalDateTime.now(), reply);
        messageModel.add(pending);
        listMessages.scrollTo(pending);
        txtMessage.clear();
        handleCancelReply();
        clearExtraReceivers();

        CompletableFuture
                .supplyAsync(() -> {
                    simulateDelay();
                    return messageService.sendMessage(user, receivers, text, reply);
                }, executor)
                .thenAccept(sent -> Platform.runLater(() -> showSent(pending, sent)))
                .exceptionally(error -> {
                    Platform.runLater(() -> {
                        showFailed(pending, error);
                    });
                    return null;
                });
    }

    /**
     * Replaces a message shown as "se trimite..." with the saved one, which has its real id and date.
     * Must be called on the JavaFX thread.
     *
     * @param pending the message shown while sending, with a temporary id
     * @param sent    the message returned by the service
     */
    private void showSent(Message pending, Message sent) {
        int index = messageModel.indexOf(pending);
        if (index >= 0) {
            messageModel.set(index, sent);
        } else {
            if (sent.getTo().contains(chatFriend) && !messageModel.contains(sent)) {
                messageModel.add(sent);
            }
        }
    }

    /**
     * Marks a message as not sent and shows the reason. Must be called on the JavaFX thread.
     *
     * @param pending the message shown while sending, with a temporary id
     * @param error   the error of the asynchronous task
     */
    private void showFailed(Message pending, Throwable error) {
        failedIds.add(pending.getId());
        listMessages.refresh();
        MessageAlert.showErrorMessage(getOwner(), "Mesajul nu a fost trimis: " + rootCause(error).getMessage());
    }

    /**
     * Makes the sending last {@value #SEND_DELAY_MS} milliseconds, like a slow network.
     * Must be called only on a thread of the executor, never on the JavaFX thread.
     */
    private static void simulateDelay() {
        try {
            Thread.sleep(SEND_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Trimiterea a fost intrerupta", e);
        }
    }

    /**
     * Returns the original error of an asynchronous task: {@link CompletableFuture} wraps
     * the exceptions of the previous steps in a {@link CompletionException}.
     *
     * @param error the error received by {@code exceptionally}
     * @return the exception thrown by the task
     */
    private static Throwable rootCause(Throwable error) {
        return error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
    }

    /**
     * Observer of the message service. Adds to the open conversation a message received
     * from the friend of that conversation, without reading the conversation again.
     * <p>
     * It is called on the thread that sent the message (a thread of the executor),
     * so everything, including the checks that read {@link #chatFriend}, runs in {@link Platform#runLater}.
     *
     * @param event the sent message
     */
    private void handleMessageEvent(MessageEvent event) {
        Message message = event.getMessage();
        Platform.runLater(() -> {
            if (message.getFrom().equals(user)) {
                return; // the sender already added the message in handleSendMessage
            }

            if (!message.getTo().contains(user)) {
                return;
            }

            if (chatFriend == null || !message.getFrom().equals(chatFriend)) {
                return;
            }

            messageModel.add(message);
            listMessages.scrollTo(message);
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
            switch (event.getType()) {
                case NEW -> {
                    if (request.getToId().equals(user.getId())) {
                        newRequests++;
                        updateNewRequestsLabel();
                        loadRequests();
                    }
                }
                case ACCEPTED -> {
                    if (request.getFromId().equals(user.getId())) {
                        loadFriends();
                    }
                    if (request.getToId().equals(user.getId())) {
                        loadFriends();
                        loadRequests();
                    }
                }
                case REJECTED -> {
                    if (request.getToId().equals(user.getId())) {
                        loadRequests();
                    }
                }
            }
        }));
    }

    /**
     * Marks the received requests as seen, so the "Cereri noi (n)" indicator disappears.
     */
    private void clearNewRequests() {
        newRequests = 0;
        updateNewRequestsLabel();
    }

    /**
     * Shows "Cereri noi (n)" next to the requests title, or nothing when there are no new requests.
     */
    private void updateNewRequestsLabel() {
        lblNewRequests.setText(newRequests == 0 ? "" : "Cereri noi (" + newRequests + ")");
    }

    /**
     * Formats a message for the chat list: the sender's first name, the time and the text,
     * with "se trimite..." or "netrimis" instead of the time for a message that is not saved,
     * preceded by the replied message on its own line for a reply.
     *
     * @param message the message to show
     * @return the text of the list cell
     */
    private String formatMessage(Message message) {
        String status;
        if (message.getId() >= 0) {
            status = message.getDate().format(TIME_FORMAT);
        } else {
            status = failedIds.contains(message.getId()) ? "netrimis" : "se trimite...";
        }
        String line = message.getFrom().getFirstName() + " (" + status + "): " + message.getText();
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
