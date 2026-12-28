package app;

import controller.LoginController;
import controller.MainController;
import controller.UserController;
import domain.Friendship;
import domain.Tuple;
import domain.User;
import domain.validators.FriendshipValidator;
import domain.validators.UserValidator;
import domain.validators.ValidationException;
import domain.validators.Validator;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.FriendRequestRepository;
import repository.FriendshipDbRepository;
import repository.Repository;
import repository.RepositoryFactory;
import repository.UserDbRepository;
import service.AuthService;
import service.FriendRequestService;
import service.MessageService;
import service.RaportService;
import service.SocialNetworkService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * JavaFX entry point of the social network application.
 */
public class StartApplication extends Application {
    private SocialNetworkService service;
    private FriendRequestService requestService;
    private RaportService raportService;
    private MessageService messageService;
    /** The only executor of the application; the messages are sent on its threads. */
    private ExecutorService executor;
    private int pageSize;
    private Stage adminStage;
    /** The open user windows, by user id (at most one window for each user). */
    private final Map<Long, Stage> userWindows = new HashMap<>();

    /**
     * Creates the application. It is called by JavaFX when the application is launched.
     */
    public StartApplication() {
    }

    /**
     * Builds the repositories and the services once, then shows the login window.
     * <p>
     * The login window is the primary stage and stays open: every successful login opens
     * a new window for that user, and the administration window is opened from a button.
     *
     * @param stage the primary stage provided by the JavaFX runtime
     * @throws IOException if the FXML file cannot be loaded
     */
    @Override
    public void start(Stage stage) throws IOException {
        RepositoryFactory factory = new RepositoryFactory("config.properties");
        pageSize = factory.getPageSize();

        Validator<User> composedUserValidator = createUserValidator();
        Validator<Friendship> friendshipValidator = createFriendshipValidator();

        Repository<Long, User> userRepository = factory.createUserRepository(composedUserValidator);
        Repository<Tuple<Long, Long>, Friendship> friendshipRepository = factory.createFriendshipRepository(friendshipValidator);

        service = createService(userRepository, friendshipRepository);
        FriendRequestRepository requestRepository = factory.createFriendRequestRepository();
        requestService = new FriendRequestService(requestRepository, service);

        // Login and reports work only on the database (targeted queries, no full table loads)
        if (!(userRepository instanceof UserDbRepository userDb)
                || !(friendshipRepository instanceof FriendshipDbRepository friendshipDb)) {
            throw new IllegalStateException("Lab 9 requires repository.type=database in config.properties");
        }
        raportService = new RaportService(userDb, friendshipDb, requestRepository);
        AuthService authService = new AuthService(userDb);
        messageService = new MessageService(factory.createMessageRepository(), service);
        executor = Executors.newFixedThreadPool(4);

        FXMLLoader loader = new FXMLLoader(StartApplication.class.getResource("/views/login-view.fxml"));
        Scene scene = new Scene(loader.load());
        LoginController controller = loader.getController();
        controller.setData(authService, this::openUserWindow, this::openAdminWindow);

        stage.setTitle("Social Network - Login");
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Stops the executor when the application closes (JavaFX calls this after the last window closes).
     * The messages that are already being sent are finished; without this, the threads of the
     * executor would keep the process alive.
     */
    @Override
    public void stop() {
        if (executor != null) {
            executor.shutdown();
        }
    }

    /**
     * Opens the window of a user who has just logged in, with the user's name in the title.
     * <p>
     * Each user has at most one window: if the user is already logged in, their window is
     * brought to the front instead of opening a second one. The window is forgotten when it closes,
     * so the user can log in again later.
     *
     * @param user the authenticated user
     */
    private void openUserWindow(User user) {
        Stage open = userWindows.get(user.getId());
        if (open != null) {
            open.toFront();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(StartApplication.class.getResource("/views/user-view.fxml"));
            Scene scene = new Scene(loader.load(), 980, 620);
            UserController controller = loader.getController();
            controller.setData(user, service, requestService, messageService, executor, pageSize);

            Stage stage = new Stage();
            stage.setTitle(user.getFirstName() + " " + user.getLastName());
            stage.setScene(scene);
            stage.setOnCloseRequest(event -> {
                controller.removeObservers();
            });
            stage.setOnHidden(event -> userWindows.remove(user.getId()));
            userWindows.put(user.getId(), stage);
            stage.show();
        } catch (IOException e) {
            throw new UncheckedIOException("The user window could not be loaded", e);
        }
    }

    /**
     * Shows the administration window (users table, friendships, friend requests, reports).
     * <p>
     * The window is created the first time and then reused: closing it only hides it,
     * so its controller is registered as an observer of the services only once.
     */
    private void openAdminWindow() {
        if (adminStage == null) {
            try {
                FXMLLoader loader = new FXMLLoader(StartApplication.class.getResource("/views/main-view.fxml"));
                Scene scene = new Scene(loader.load(), 1150, 640);
                MainController controller = loader.getController();
                controller.setService(service, pageSize);
                controller.setRequestService(requestService);
                controller.setRaportService(raportService);

                adminStage = new Stage();
                adminStage.setTitle("Social Network - Administrare");
                adminStage.setScene(scene);
            } catch (IOException e) {
                throw new UncheckedIOException("The administration window could not be loaded", e);
            }
        }
        adminStage.show();
        adminStage.toFront();
    }

    /**
     * Launches the JavaFX application.
     *
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        launch(args);
    }

    /**
     * Creates the user validator: the base {@link UserValidator} composed, with {@code andThen},
     * with a lambda rule that requires the names to start with a capital letter.
     *
     * @return the composed user validator
     */
    private Validator<User> createUserValidator() {
        // Base validator from Lab 3 (unmodified strategy)
        Validator<User> baseUserValidator = new UserValidator();

        // New validation rule defined strictly as a lambda expression without new classes
        Validator<User> nameCapitalizationValidator = user -> {
            if (user != null) {
                if (user.getFirstName() != null && !Character.isUpperCase(user.getFirstName().charAt(0))) {
                    throw new ValidationException("First name must start with a capital letter!");
                }
                if (user.getLastName() != null && !Character.isUpperCase(user.getLastName().charAt(0))) {
                    throw new ValidationException("Last name must start with a capital letter!");
                }
            }
        };

        // Composed validator using default andThen method
        Validator<User> composedUserValidator = baseUserValidator.andThen(nameCapitalizationValidator);
        return composedUserValidator;
    }

    /**
     * Creates the friendship validator.
     *
     * @return the friendship validator
     */
    private Validator<Friendship> createFriendshipValidator() {
        return new FriendshipValidator();
    }

    /**
     * Builds the social network service on top of the users and friendships repositories.
     *
     * @param userRepository       the users repository
     * @param friendshipRepository the friendships repository
     * @return the social network service used by the GUI
     */
    private SocialNetworkService createService(Repository<Long, User> userRepository, Repository<Tuple<Long, Long>, Friendship> friendshipRepository) {
        return new SocialNetworkService(userRepository, friendshipRepository);
    }
}
