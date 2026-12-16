package repository;

import domain.Friendship;
import domain.Tuple;
import domain.User;
import domain.validators.Validator;
import repository.exceptions.RepositoryException;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Function;

/**
 * Factory class responsible for instantiating the appropriate repository implementations
 * based on configuration properties, using functional mappings instead of conditional branching.
 */
public class RepositoryFactory {
    private final Properties properties = new Properties();
    private final Map<String, Function<Validator<User>, Repository<Long, User>>> userRepoCreators = new HashMap<>();
    private final Map<String, Function<Validator<Friendship>, Repository<Tuple<Long, Long>, Friendship>>> friendshipRepoCreators = new HashMap<>();

    /**
     * Initializes the factory by loading settings from the given properties file path
     * and configuring the creation strategies.
     *
     * @param configPath path to the configuration file
     * @throws RepositoryException if configuration cannot be loaded
     */
    public RepositoryFactory(String configPath) {
        try (InputStream input = new FileInputStream(configPath)) {
            properties.load(input);
        } catch (IOException e) {
            throw new RepositoryException("Failed to load configuration properties from: " + configPath, e);
        }

        initCreators();
    }

    /**
     * Registers the repository creation strategies inside functional maps.
     */
    private void initCreators() {
        userRepoCreators.put("memory", InMemoryRepository::new);
        userRepoCreators.put("file", validator -> {
            String userFile = properties.getProperty("data.users", "data/utilizatori.txt");
            UserFileRepository fileRepo = new UserFileRepository(validator, userFile);
            fileRepo.loadData();
            return fileRepo;
        });
        userRepoCreators.put("database", validator -> {
            String url = properties.getProperty("db.url");
            String user = properties.getProperty("db.user");
            String pass = properties.getProperty("db.password");
            return new UserDbRepository(validator, url, user, pass);
        });

        friendshipRepoCreators.put("memory", InMemoryRepository::new);
        friendshipRepoCreators.put("file", validator -> {
            String friendshipFile = properties.getProperty("data.friendships", "data/prietenii.txt");
            FriendshipFileRepository fileRepo = new FriendshipFileRepository(validator, friendshipFile);
            fileRepo.loadData();
            return fileRepo;
        });
        friendshipRepoCreators.put("database", validator -> {
            String url = properties.getProperty("db.url");
            String user = properties.getProperty("db.user");
            String pass = properties.getProperty("db.password");
            return new FriendshipDbRepository(validator, url, user, pass);
        });
    }

    /**
     * Creates and returns a repository for User entities based on the configured repository type.
     *
     * @param validator the validator to inject into the repository
     * @return initialized User repository instance
     */
    public Repository<Long, User> createUserRepository(Validator<User> validator) {
        String repoType = properties.getProperty("repository.type", "memory").trim().toLowerCase();
        return Optional.ofNullable(userRepoCreators.get(repoType))
                .orElse(userRepoCreators.get("memory"))
                .apply(validator);
    }

    /**
     * Creates and returns a repository for Friendship entities based on the configured repository type.
     *
     * @param validator the validator to inject into the repository
     * @return initialized Friendship repository instance
     */
    public Repository<Tuple<Long, Long>, Friendship> createFriendshipRepository(Validator<Friendship> validator) {
        String repoType = properties.getProperty("repository.type", "memory").trim().toLowerCase();
        return Optional.ofNullable(friendshipRepoCreators.get(repoType))
                .orElse(friendshipRepoCreators.get("memory"))
                .apply(validator);
    }

    /**
     * Creates the friend request repository. Friend requests are kept only in the database,
     * so this always returns a {@link CererePrietenieDbRepository}, whatever {@code repository.type} is.
     *
     * @return the friend request repository, using the {@code db.*} properties
     */
    public FriendRequestRepository createFriendRequestRepository() {
        String url = properties.getProperty("db.url").trim();
        String user = properties.getProperty("db.user").trim();
        String password = properties.getProperty("db.password").trim();
        return new CererePrietenieDbRepository(url, user, password);
    }

    /**
     * Creates the message repository. Messages are kept only in the database,
     * so this always returns a {@link MessageDbRepository}, whatever {@code repository.type} is.
     *
     * @return the message repository, using the {@code db.*} properties
     */
    public MessageDbRepository createMessageRepository() {
        String url = properties.getProperty("db.url").trim();
        String user = properties.getProperty("db.user").trim();
        String password = properties.getProperty("db.password").trim();
        return new MessageDbRepository(url, user, password);
    }

    /**
     * Retrieves the configured page size from the properties file.
     *
     * @return the configured page size (defaults to 5 if not specified)
     * @throws IllegalArgumentException if the configured page size is not a valid positive integer
     */
    public int getPageSize() {
        String raw = properties.getProperty("page.size", "5").trim();
        int pageSize = Integer.parseInt(raw);
        if (pageSize <= 0) {
            throw new IllegalArgumentException("Configured page.size must be greater than zero");
        }
        return pageSize;
    }
}