package service;

import domain.reports.ActivityEvent;
import domain.reports.FriendSuggestion;
import domain.reports.UserStat;
import domain.reports.UserStatistics;
import repository.FriendRequestRepository;
import repository.FriendshipDbRepository;
import repository.UserDbRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Service that computes the reports of the social network (R1 - R4).
 * <p>
 * The database filters and aggregates the data; this service only combines,
 * sorts and groups the rows it receives, using streams. The results are records.
 */
public class RaportService {
    private final UserDbRepository userRepo;
    private final FriendshipDbRepository friendshipRepo;
    private final FriendRequestRepository friendRequestRepo;

    /**
     * Creates the report service on top of the database repositories.
     *
     * @param userRepo          the users repository
     * @param friendshipRepo    the friendships repository
     * @param friendRequestRepo the friend requests repository
     */
    public RaportService(UserDbRepository userRepo, FriendshipDbRepository friendshipRepo,
                         FriendRequestRepository friendRequestRepo) {
        this.userRepo = userRepo;
        this.friendshipRepo = friendshipRepo;
        this.friendRequestRepo = friendRequestRepo;
    }

    /**
     * R1: the friendships created and the friend requests sent or received by a user
     * between two dates (both inclusive), in chronological order.
     *
     * @param userId the id of the current user
     * @param from   the first day of the period
     * @param to     the last day of the period
     * @return the events of the period, sorted by date
     * @throws IllegalArgumentException if a date is missing or {@code from} is after {@code to}
     */
    public List<ActivityEvent> getActivity(Long userId, LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both dates are required!");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("From date cannot be after to date!");
        }
        throw new UnsupportedOperationException("R1 - etapa 3");
    }

    /**
     * R2: the first {@code n} users by number of friends; users with the same number
     * of friends are ordered by name.
     *
     * @param n how many users to return
     * @return the top users, in descending order of their number of friends
     */
    public List<UserStat> getTopUsers(int n) {
        throw new UnsupportedOperationException("R2 - etapa 4");
    }

    /**
     * R3: the friends of the friends of a user who are not yet friends with that user,
     * in descending order of the number of mutual friends.
     *
     * @param userId the id of the current user
     * @return the friend suggestions
     */
    public List<FriendSuggestion> getSuggestions(Long userId) {
        throw new UnsupportedOperationException("R3 - etapa 5");
    }

    /**
     * R4: the number of friend requests of a user for each status and
     * the number of new friendships of the user for each month.
     *
     * @param userId the id of the current user
     * @return the statistics of the user
     */
    public UserStatistics getUserStatistics(Long userId) {
        throw new UnsupportedOperationException("R4 - etapa 6");
    }
}
