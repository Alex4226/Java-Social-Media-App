package repository;

import domain.CererePrietenie;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for friend requests with queries that are filtered by the storage itself
 * (for the database, with a {@code WHERE} clause that uses the indexes), so that
 * the service never has to load all the requests to look for a few of them.
 */
public interface FriendRequestRepository extends Repository<Long, CererePrietenie> {
    /**
     * Checks whether there is a {@code PENDING} request between two users, in either direction.
     *
     * @param id1 the id of the first user; must not be {@code null}
     * @param id2 the id of the second user; must not be {@code null}
     * @return {@code true} if a pending request exists from {@code id1} to {@code id2}
     *         or from {@code id2} to {@code id1}
     * @throws IllegalArgumentException if an id is {@code null}
     * @throws repository.exceptions.RepositoryException if a storage error occurs
     */
    boolean existsPendingBetween(Long id1, Long id2);

    /**
     * Finds the {@code PENDING} requests received by a user, the newest first.
     *
     * @param userId the id of the user who received the requests; must not be {@code null}
     * @return the pending requests sent to this user; an empty list if there are none
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     * @throws repository.exceptions.RepositoryException if a storage error occurs
     */
    List<CererePrietenie> findPendingTo(Long userId);

    /**
     * Finds the requests sent or received by a user in a period, whatever their status.
     * <p>
     * The period is half-open: {@code from} is included and {@code to} is excluded, so the
     * service passes the start of the first day and the start of the day after the last one.
     * A request was sent by the user if its {@code fromId} is {@code userId}, otherwise it was received.
     *
     * @param userId the id of the user; must not be {@code null}
     * @param from   the first moment of the period (inclusive); must not be {@code null}
     * @param to     the end of the period (exclusive); must not be {@code null}
     * @return the requests of the user in the period, in no particular order;
     *         an empty list if there are none
     * @throws IllegalArgumentException if an argument is {@code null}
     * @throws repository.exceptions.RepositoryException if a storage error occurs
     */
    List<CererePrietenie> findByUserBetween(Long userId, LocalDateTime from, LocalDateTime to);

    /**
     * Finds all the requests sent or received by a user, whatever their status and date.
     * <p>
     * A request was sent by the user if its {@code fromId} is {@code userId}, otherwise it was received.
     *
     * @param userId the id of the user; must not be {@code null}
     * @return the requests of the user, in no particular order; an empty list if there are none
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     * @throws repository.exceptions.RepositoryException if a storage error occurs
     */
    List<CererePrietenie> findByUser(Long userId);
}
