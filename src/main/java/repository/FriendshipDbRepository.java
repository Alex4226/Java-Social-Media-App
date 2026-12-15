package repository;

import domain.Friendship;
import domain.Tuple;
import domain.User;
import domain.validators.Validator;
import repository.exceptions.RepositoryException;
import util.paging.Page;
import util.paging.Pageable;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * PostgreSQL database repository implementation for {@link Friendship} entities.
 * Stores symmetric user relationships with canonical ID ordering ({@code id1 < id2}).
 */
public class FriendshipDbRepository implements Repository<Tuple<Long, Long>, Friendship> {
    private final Validator<Friendship> validator;
    private final String url;
    private final String username;
    private final String password;

    /**
     * Constructs a new {@code FriendshipDbRepository} with the given validator and database connection parameters.
     *
     * @param validator the validator used to validate {@link Friendship} entities before persistence operations
     * @param url       the JDBC URL used to connect to the PostgreSQL database
     * @param username  the username credential for authenticating with the database
     * @param password  the password credential for authenticating with the database
     */
    public FriendshipDbRepository(Validator<Friendship> validator, String url, String username, String password) {
        this.validator = validator;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * Normalizes a composite friendship ID so that the smaller user ID is always placed on the left ({@code id1 < id2}).
     *
     * @param id the {@link Tuple} containing the two user IDs
     * @return a normalized {@link Tuple} with {@code left <= right}
     * @throws IllegalArgumentException if {@code id} or either of its elements is {@code null}
     */
    private Tuple<Long, Long> normalizeId(Tuple<Long, Long> id) {
        if (id == null || id.getLeft() == null || id.getRight() == null) {
            throw new IllegalArgumentException("Friendship ID and its components must not be null");
        }
        return new Tuple<>(Math.min(id.getLeft(), id.getRight()), Math.max(id.getLeft(), id.getRight()));
    }

    /**
     * Extracts a {@link Friendship} entity from the current row of the given {@link ResultSet}.
     *
     * @param rs the {@link ResultSet} positioned at a valid friendship record
     * @return the constructed {@link Friendship} instance with a normalized composite ID
     * @throws SQLException if a database access error occurs or a column label is invalid
     */
    private Friendship extractFriendship(ResultSet rs) throws SQLException {
        long id1 = rs.getLong("id1");
        long id2 = rs.getLong("id2");
        Timestamp time = rs.getTimestamp("friends_from");
        LocalDateTime date = (time != null) ? time.toLocalDateTime() : null;
        return new Friendship(normalizeId(new Tuple<>(id1, id2)), date);
    }

    @Override
    public Optional<Friendship> find(Tuple<Long, Long> id) {
        Tuple<Long, Long> normalizedId = normalizeId(id);
        String sql = "SELECT id1, id2, friends_from FROM friendships WHERE id1 = ? AND id2 = ?";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, normalizedId.getLeft());
            stmt.setLong(2, normalizedId.getRight());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(extractFriendship(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error while finding friendship", e);
        }
    }

    /**
     * Finds all the friendships of a user, whatever their date, in no particular order.
     * <p>
     * The rows are read with {@code id1 = ?} (primary key) and {@code id2 = ?}
     * ({@code friendships_id2_idx}) joined by {@code UNION ALL} instead of an {@code OR},
     * so only the rows of this user are read. The two ids of a friendship are different,
     * so no row is returned twice. The ids are kept as stored; the caller picks the one
     * that is not {@code userId}.
     *
     * @param userId the id of the user; must not be {@code null}
     * @return the friendships of the user; an empty list if the user has no friends
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     * @throws RepositoryException      if a database error occurs
     */
    public List<Friendship> findByUser(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("Id cannot be null");
        }

        List<Friendship> friendships = new ArrayList<>();
        String sql = "SELECT id1, id2, friends_from FROM friendships WHERE id1 = ?\n" +
                "UNION ALL\n" +
                "SELECT id1, id2, friends_from FROM friendships WHERE id2 = ?";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            stmt.setLong(2, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    friendships.add(extractFriendship(rs));
                }
                return friendships;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error while finding user friends", e);
        }
    }

    /**
     * Finds the friendships of a user created in a period, in no particular order.
     * <p>
     * The period is half-open: {@code from} is included and {@code to} is excluded, so the
     * service passes the start of the first day and the start of the day after the last one.
     * The rows are read with {@code id1 = ?} (primary key) and {@code id2 = ?}
     * ({@code friendships_id2_idx}) joined by {@code UNION ALL}, so only the rows of this user are read.
     * The ids of each friendship are kept as stored; the caller picks the one that is not {@code userId}.
     *
     * @param userId the id of the user; must not be {@code null}
     * @param from   the first moment of the period (inclusive); must not be {@code null}
     * @param to     the end of the period (exclusive); must not be {@code null}
     * @return the friendships of the user created in the period; an empty list if there are none
     * @throws IllegalArgumentException if an argument is {@code null}
     * @throws RepositoryException      if a database error occurs
     */
    public List<Friendship> findByUserBetween(Long userId, LocalDateTime from, LocalDateTime to) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        if (from == null || to == null) {
            throw new IllegalArgumentException("From and to date cannot be null");
        }
        List<Friendship> friendships = new ArrayList<>();
        String sql = "SELECT id1, id2, friends_from FROM friendships\n" +
                "WHERE id1 = ? AND friends_from >= ? AND friends_from < ?\n" +
                "UNION ALL\n" +
                "SELECT id1, id2, friends_from FROM friendships\n" +
                "WHERE id2 = ? AND friends_from >= ? AND friends_from < ?";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            stmt.setTimestamp(2, Timestamp.valueOf(from));
            stmt.setTimestamp(3, Timestamp.valueOf(to));
            stmt.setLong(4, userId);
            stmt.setTimestamp(5, Timestamp.valueOf(from));
            stmt.setTimestamp(6, Timestamp.valueOf(to));
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    friendships.add(extractFriendship(rs));
                }
                return friendships;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error while getting friendships", e);
        }
    }

    @Override
    public Iterable<Friendship> getAll() {
        List<Friendship> friendships = new ArrayList<>();
        String sql = "SELECT id1, id2, friends_from FROM friendships";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                friendships.add(extractFriendship(rs));
            }
            return friendships;
        } catch (SQLException e) {
            throw new RepositoryException("Database error while retrieving friendships", e);
        }
    }

    @Override
    public Optional<Friendship> add(Friendship entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Friendship entity must not be null");
        }
        validator.validate(entity);
        Tuple<Long, Long> normalizedId = normalizeId(entity.getId());
        entity.setId(normalizedId);

        String sql = "INSERT INTO friendships (id1, id2, friends_from) VALUES (?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, normalizedId.getLeft());
            stmt.setLong(2, normalizedId.getRight());
            LocalDateTime date = (entity.getDate() != null) ? entity.getDate() : LocalDateTime.now();
            stmt.setTimestamp(3, Timestamp.valueOf(date));
            stmt.executeUpdate();
            return Optional.empty();
        } catch (SQLException e) {
            throw new RepositoryException("Database error while adding friendship", e);
        }
    }

    @Override
    public Optional<Friendship> delete(Tuple<Long, Long> id) {
        Tuple<Long, Long> normalizedId = normalizeId(id);
        Optional<Friendship> existing = find(normalizedId);
        if (existing.isEmpty()) {
            return Optional.empty();
        }

        String sql = "DELETE FROM friendships WHERE id1 = ? AND id2 = ?";
        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, normalizedId.getLeft());
            stmt.setLong(2, normalizedId.getRight());
            stmt.executeUpdate();
            return existing;
        } catch (SQLException e) {
            throw new RepositoryException("Database error while deleting friendship", e);
        }
    }

    @Override
    public Optional<Friendship> update(Friendship entity) {
        if (entity == null || entity.getId() == null) {
            throw new IllegalArgumentException("Friendship entity must not be null");
        }
        validator.validate(entity);
        Tuple<Long, Long> normalizedId = normalizeId(entity.getId());

        String sql = "UPDATE friendships SET friends_from = ? WHERE id1 = ? AND id2 = ?";
        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            LocalDateTime date = (entity.getDate() != null) ? entity.getDate() : LocalDateTime.now();
            stmt.setTimestamp(1, Timestamp.valueOf(date));
            stmt.setLong(2, normalizedId.getLeft());
            stmt.setLong(3, normalizedId.getRight());
            int rowsAffected = stmt.executeUpdate();
            return (rowsAffected > 0) ? Optional.empty() : Optional.of(entity);
        } catch (SQLException e) {
            throw new RepositoryException("Database error while updating friendship", e);
        }
    }

    /**
     * Retrieves a paginated list of friends for a given user using a single SQL query.
     * <p>
     * The friend ids are taken with two simple conditions joined by {@code UNION ALL}:
     * {@code id1 = ?} uses the primary key {@code (id1, id2)} and {@code id2 = ?} uses the index
     * {@code friendships_id2_idx}, so only the rows of this user are read. The total number of
     * friends comes from {@code COUNT(*) OVER()} in the same query.
     *
     * @param userId   the ID of the user whose friends are retrieved, must not be null
     * @param pageable pagination parameters specifying page number and page size, must not be null
     * @return a {@link Page} containing the user's friends on the requested page and the total number of friends
     * @throws IllegalArgumentException if {@code userId} or {@code pageable} is null
     * @throws RepositoryException      if a database access error occurs
     */
    public Page<User> findFriendsOnPage(Long userId, Pageable pageable) {
        if (userId == null || pageable == null) {
            throw new IllegalArgumentException("User ID and pageable cannot be null");
        }

        List<User> friends = new ArrayList<>();
        int totalCount = 0;
        int offset = pageable.getPageNumber() * pageable.getPageSize();

        String sql = "SELECT u.id, u.first_name, u.last_name, u.email, COUNT(*) OVER() AS total_count " +
                "FROM (SELECT id2 AS friend_id FROM friendships WHERE id1 = ? " +
                "      UNION ALL " +
                "      SELECT id1 AS friend_id FROM friendships WHERE id2 = ?) f " +
                "JOIN users u ON u.id = f.friend_id " +
                "ORDER BY u.id " +
                "LIMIT ? OFFSET ?";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setLong(1, userId);
            stmt.setLong(2, userId);
            stmt.setInt(3, pageable.getPageSize());
            stmt.setInt(4, offset);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    totalCount = rs.getInt("total_count");
                    friends.add(new User(
                            rs.getLong("id"),
                            rs.getString("first_name"),
                            rs.getString("last_name"),
                            rs.getString("email")
                    ));
                }
            }

            return new Page<>(friends, totalCount);

        } catch (SQLException e) {
            throw new RepositoryException("Database error while getting friendships page", e);
        }
    }

    /**
     * Counts the friends of every user and returns the users with the most friends.
     * <p>
     * The database does the counting: each friendship is read once as {@code id1} and once as
     * {@code id2} ({@code UNION ALL}, index-only scans), grouped by user and ordered by the count.
     * {@code FETCH FIRST n ROWS WITH TIES} returns the first {@code n} users and also every user
     * with the same count as the last one, so that the caller can break the ties by name.
     * Only these few rows reach Java, never the millions of friendships.
     *
     * @param n how many users are needed; must be positive
     * @return id of the user mapped to their number of friends; at least {@code n} entries
     *         (more when there are ties), fewer only if fewer users have friends
     * @throws IllegalArgumentException if {@code n} is not positive
     * @throws RepositoryException      if a database error occurs
     */
    public Map<Long, Long> findTopFriendCounts(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("N must be positive");
        }

        Map<Long, Long> topFriends = new HashMap<>();

        String sql = "SELECT user_id, COUNT(*) AS friend_count\n" +
                "FROM (SELECT id1 AS user_id FROM friendships\n" +
                "      UNION ALL\n" +
                "      SELECT id2 FROM friendships) f\n" +
                "GROUP BY user_id\n" +
                "ORDER BY friend_count DESC\n" +
                "FETCH FIRST (?) ROWS WITH TIES";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, n);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Long userId = rs.getLong(1);
                    Long friendCount = rs.getLong(2);
                    topFriends.put(userId, friendCount);
                }
                return topFriends;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error while getting top friends", e);
        }

    }

    /**
     * Returns the network of a user: every friendship that has a friend of the user at one end.
     * <p>
     * This includes the friendships between the user and the friends, and the friendships of each
     * friend with other users (the friends of the friends). Everything comes from a single query:
     * a {@code WITH} clause takes the ids of the friends ({@code id1 = ?} on the primary key,
     * {@code id2 = ?} on {@code friendships_id2_idx}), then two branches joined by {@code UNION ALL}
     * read their friendships through the same two indexes. A friendship between two friends of the
     * user is returned twice, once by each branch; the caller removes duplicates with a set.
     * The ids of each friendship are kept as stored.
     *
     * @param userId the id of the user; must not be {@code null}
     * @return the friendships of the network; an empty list if the user has no friends
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     * @throws RepositoryException      if a database error occurs
     */
    public List<Friendship> findNetwork(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("Id cannot be null");
        }

        List<Friendship> network = new ArrayList<>();
        String sql = "WITH friends AS (\n" +
                "    SELECT id2 AS friend_id FROM friendships WHERE id1 = ?\n" +
                "    UNION ALL\n" +
                "    SELECT id1 FROM friendships WHERE id2 = ?\n" +
                ")\n" +
                "SELECT id1, id2, friends_from FROM friendships WHERE id1 IN (SELECT friend_id FROM friends)\n" +
                "UNION ALL\n" +
                "SELECT id1, id2, friends_from FROM friendships WHERE id2 IN (SELECT friend_id FROM friends)";

        try (Connection conn = DriverManager.getConnection(url, username, password);
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, userId);
            stmt.setLong(2, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    network.add(extractFriendship(rs));
                }
                return network;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error while getting network", e);
        }
    }
}