package controller;

import domain.User;
import domain.reports.ActivityEvent;
import domain.reports.ActivityType;
import domain.reports.FriendSuggestion;
import domain.reports.UserStat;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import repository.exceptions.RepositoryException;
import service.RaportService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Controller of the reports window ({@code raport-view.fxml}).
 * <p>
 * The window has one tab for each report: the activity of the current user in a period (R1),
 * the top N users by number of friends (R2), the friend suggestions for the current user (R3)
 * and the statistics of the current user (R4). A report is computed only when its button is pressed.
 * Invalid input and empty reports are shown with {@link MessageAlert}, never as exceptions.
 */
public class RaportController {
    @FXML
    private Label lblUser;

    // R1 - activity in a period
    @FXML
    private DatePicker dpFrom;
    @FXML
    private DatePicker dpTo;
    @FXML
    private Button btnActivity;
    @FXML
    private TableView<ActivityEvent> tableActivity;
    @FXML
    private TableColumn<ActivityEvent, String> colActDate, colActType, colActUser, colActStatus;

    // R2 - top N users by number of friends
    @FXML
    private Spinner<Integer> spinnerN;
    @FXML
    private Button btnTopUsers;
    @FXML
    private ProgressIndicator progressTop;
    @FXML
    private TableView<UserStat> tableTopUsers;
    @FXML
    private TableColumn<UserStat, Long> colTopId;
    @FXML
    private TableColumn<UserStat, String> colTopName;
    @FXML
    private TableColumn<UserStat, Long> colTopFriends;

    // R3 - friend suggestions
    @FXML
    private Button btnSuggestions;
    @FXML
    private Label lblSuggestionsCount;
    @FXML
    private TableView<FriendSuggestion> tableSuggestions;
    @FXML
    private TableColumn<FriendSuggestion, String> colSugName;
    @FXML
    private TableColumn<FriendSuggestion, Long> colSugMutual;

    // R4 - statistics
    @FXML
    private Button btnStatistics;
    @FXML
    private PieChart pieStatus;
    @FXML
    private BarChart<String, Number> barMonths;

    private RaportService raportService;
    private User currentUser;

    private final ObservableList<ActivityEvent> activityModel = FXCollections.observableArrayList();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    /**
     * Configures the tables and the charts.
     * <p>
     * Called by the {@code FXMLLoader} after the {@code @FXML} fields are injected and before
     * {@link #setData(RaportService, User)}, so the service must not be used here.
     */
    @FXML
    public void initialize() {
        // TODO (Alex, la fiecare tab): coloanele tabelului tabului respectiv
        tableActivity.setItems(activityModel);

        colActDate.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().date().format(DATE_FORMAT)));
        colActDate.setSortable(false);

        colActType.setCellValueFactory(c -> new SimpleStringProperty(typeText(c.getValue().type())));
        colActType.setSortable(false);

        colActUser.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().otherUser().getFirstName() + " " + c.getValue().otherUser().getLastName()));
        colActUser.setSortable(false);

        colActStatus.setCellValueFactory(c -> new SimpleStringProperty((c.getValue().status() == null) ? "-" : c.getValue().status().name()));
        colActStatus.setSortable(false);
    }

    /**
     * Sets the report service and the user the reports are computed for.
     * Must be called before the window is shown.
     *
     * @param raportService the report service
     * @param currentUser   the current user
     */
    public void setData(RaportService raportService, User currentUser) {
        this.raportService = raportService;
        this.currentUser = currentUser;
        lblUser.setText("Rapoarte pentru " + currentUser.getFirstName() + " " + currentUser.getLastName());
    }

    /**
     * Shows the activity of the current user (R1) between the two dates chosen in the date pickers:
     * the friendships created and the friend requests sent or received, in chronological order.
     * <p>
     * A missing date or a start date after the end date is reported with a warning and no report
     * is computed; an empty report is reported with an information message. The table is cleared
     * first, so it never shows the result of a previous period.
     */
    @FXML
    private void handleActivity() {
        activityModel.clear();
        LocalDate from = dpFrom.getValue();
        LocalDate to = dpTo.getValue();

        if (from == null || to == null) {
            MessageAlert.showMessage(getOwner(), Alert.AlertType.WARNING, "Data lipsa", "Alege ambele date ale perioadei");
            return;
        }

        if (from.isAfter(to)) {
            MessageAlert.showMessage(getOwner(), Alert.AlertType.WARNING, "Perioada invalida", "Data de inceput este dupa data de sfarsit");
            return;
        }

        runSafely(() -> {
            List<ActivityEvent> events = raportService.getActivity(currentUser.getId(), from, to);
            activityModel.setAll(events);
            if (events.isEmpty()) {
                MessageAlert.showMessage(getOwner(), Alert.AlertType.INFORMATION, "Raport gol", "Nicio activitate intre " + from.toString() + " si " + to.toString());
            }
        });
    }

    @FXML
    private void handleTopUsers() {
        // TODO (Alex, R2)
    }

    @FXML
    private void handleSuggestions() {
        // TODO (Alex, R3)
    }

    @FXML
    private void handleStatistics() {
        // TODO (Alex, R4)
    }

    /**
     * Runs an action and shows an error message if it throws an exception that means invalid
     * input ({@link IllegalArgumentException}) or a database error ({@link RepositoryException}).
     * No stack trace is printed and other exceptions are not caught.
     *
     * @param action the action to run, usually a call to the report service
     */
    private void runSafely(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            MessageAlert.showErrorMessage(getOwner(), "Date invalide: " + e.getMessage());
        } catch (RepositoryException e) {
            MessageAlert.showErrorMessage(getOwner(), "Eroare la baza de date: " + e.getMessage());
        }
    }

    /**
     * Returns the reports window, used as the owner of the dialogs.
     *
     * @return the reports window, or {@code null} if it is not shown yet
     */
    private Stage getOwner() {
        if (lblUser.getScene() == null) {
            return null;
        }
        return (Stage) lblUser.getScene().getWindow();
    }

    /**
     * Returns the text shown in the reports window for a kind of activity event.
     *
     * @param type the kind of event
     * @return the Romanian label of the event kind
     */
    private static String typeText(ActivityType type) {
        return switch (type) {
            case FRIENDSHIP -> "Prietenie";
            case REQUEST_SENT -> "Cerere trimisa";
            case REQUEST_RECEIVED -> "Cerere primita";
        };
    }
}
