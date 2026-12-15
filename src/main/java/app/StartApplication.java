package app;

import controller.MainController;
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
import service.FriendRequestService;
import service.RaportService;
import service.SocialNetworkService;

import java.io.IOException;

/**
 * JavaFX entry point of the social network application.
 */
public class StartApplication extends Application {

    /**
     * Creates the application. It is called by JavaFX when the application is launched.
     */
    public StartApplication() {
    }

    /**
     * Builds the service, loads the main window from its FXML file,
     * gives the service and the page size to the window's controller and shows the window.
     *
     * @param stage the primary stage provided by the JavaFX runtime
     * @throws IOException if the FXML file cannot be loaded
     */
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(StartApplication.class.getResource("/views/main-view.fxml"));
        Scene scene = new Scene(loader.load(), 1150, 640);
        MainController controller = loader.getController();

        RepositoryFactory factory = new RepositoryFactory("config.properties");

        Validator<User> composedUserValidator = createUserValidator();
        Validator<Friendship> friendshipValidator = createFriendshipValidator();

        Repository<Long, User> userRepository = factory.createUserRepository(composedUserValidator);
        Repository<Tuple<Long, Long>, Friendship> friendshipRepository = factory.createFriendshipRepository(friendshipValidator);

        SocialNetworkService service = createService(userRepository, friendshipRepository);
        FriendRequestRepository requestRepository = factory.createFriendRequestRepository();
        FriendRequestService requestService = new FriendRequestService(requestRepository, service);

        // The reports work only on the database (targeted queries, no full table loads)
        if (!(userRepository instanceof UserDbRepository userDb)
                || !(friendshipRepository instanceof FriendshipDbRepository friendshipDb)) {
            throw new IllegalStateException("Reports require repository.type=database in config.properties");
        }
        RaportService raportService = new RaportService(userDb, friendshipDb, requestRepository);

        controller.setService(service, factory.getPageSize());
        controller.setRequestService(requestService);
        controller.setRaportService(raportService);
        stage.setTitle("Social Network");
        stage.setScene(scene);
        stage.show();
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
