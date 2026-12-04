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
import repository.Repository;
import repository.RepositoryFactory;
import service.FriendRequestService;
import service.SocialNetworkService;

import java.io.IOException;

/**
 * JavaFX entry point of the social network application.
 */
public class StartApplication extends Application {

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
        Scene scene = new Scene(loader.load(), 1100, 550);
        MainController controller = loader.getController();

        RepositoryFactory factory = new RepositoryFactory("config.properties");

        SocialNetworkService service = createService(factory);
        FriendRequestService requestService = new FriendRequestService(factory.createFriendRequestRepository(), service);

        controller.setService(service, factory.getPageSize());
        controller.setRequestService(requestService);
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
     * Creates the validators and the repositories (through {@link RepositoryFactory},
     * configured by {@code config.properties}) and builds the service on top of them.
     *
     * @param factory the factory that creates the repositories
     * @return the social network service used by the GUI
     */
    private SocialNetworkService createService(RepositoryFactory factory) {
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

        Validator<Friendship> friendshipValidator = new FriendshipValidator();

        Repository<Long, User> userRepository = factory.createUserRepository(composedUserValidator);
        Repository<Tuple<Long, Long>, Friendship> friendshipRepository = factory.createFriendshipRepository(friendshipValidator);

        SocialNetworkService service = new SocialNetworkService(userRepository, friendshipRepository);

        return service;
    }
}