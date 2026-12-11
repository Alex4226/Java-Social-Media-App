package service;

import domain.CererePrietenie;
import domain.Friendship;
import domain.Status;
import domain.User;
import domain.reports.*;
import repository.FriendRequestRepository;
import repository.FriendshipDbRepository;
import repository.UserDbRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toMap;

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
     * <p>
     * The data comes from three queries, whatever the number of events: the friendships of the
     * period, the requests of the period and, in a single {@code findByIds}, the other users.
     * The two kinds of events are joined with {@link Stream#concat}, sorted by date and collected.
     *
     * @param userId the id of the current user
     * @param from   the first day of the period
     * @param to     the last day of the period
     * @return the events of the period, sorted by date;
     *         an empty list if the user has no activity in the period
     * @throws IllegalArgumentException if {@code userId} or a date is missing,
     *                                  or {@code from} is after {@code to}
     */
    public List<ActivityEvent> getActivity(Long userId, LocalDate from, LocalDate to) {
        if (userId == null) {
            throw new IllegalArgumentException("User id is required!");
        }
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both dates are required!");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("From date cannot be after to date!");
        }

        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        List<Friendship> friendships = friendshipRepo.findByUserBetween(userId, start, end);
        List<CererePrietenie> requests = friendRequestRepo.findByUserBetween(userId, start, end);

        Set<Long> otherIds = Stream.concat(
                        friendships.stream().map(f -> otherId(f, userId)),
                        requests.stream().map(r -> otherId(r, userId)))
                .collect(Collectors.toSet());
        Map<Long, User> users = userRepo.findByIds(otherIds).stream().collect(toMap(User::getId, Function.identity()));

        Stream<ActivityEvent> friendshipEvents = friendships.stream()
                .map(f -> new ActivityEvent(
                        f.getDate(),
                        ActivityType.FRIENDSHIP,
                        users.get(otherId(f, userId)),
                        null));
        Stream<ActivityEvent> requestEvents = requests.stream()
                .map(r -> new ActivityEvent(
                        r.getDate(),
                        r.getFromId().equals(userId) ? ActivityType.REQUEST_SENT : ActivityType.REQUEST_RECEIVED,
                        users.get(otherId(r, userId)),
                        r.getStatus()
                ));
        return Stream.concat(friendshipEvents, requestEvents)
                .sorted(Comparator.comparing(ActivityEvent::date))
                .collect(Collectors.toList());
    }

    /**
     * R2: the first {@code n} users by number of friends; users with the same number
     * of friends are ordered by name (last name, then first name).
     * <p>
     * The database counts the friends and returns only the candidates, including the ties with
     * the {@code n}-th user; the users are loaded with a single {@code findByIds}. The ranking
     * (count descending, then name) and the cut to {@code n} are done with a stream.
     *
     * @param n how many users to return; must be positive
     * @return the top users, in descending order of their number of friends
     * @throws IllegalArgumentException if {@code n} is not positive
     */
    public List<UserStat> getTopUsers(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("N must be positive!");
        }

        Map<Long, Long> counts = friendshipRepo.findTopFriendCounts(n);

        Map<Long, User> users = userRepo.findByIds(counts.keySet()).stream()
                .collect(toMap(User::getId, Function.identity()));

        return counts.entrySet().stream()
                .map(e -> new UserStat(users.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(UserStat::friendCount).reversed()
                        .thenComparing(s -> s.user().getLastName())
                        .thenComparing(s -> s.user().getFirstName()))
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * R3: the friends of the friends of a user who are not yet friends with that user,
     * in descending order of the number of mutual friends; suggestions with the same number
     * of mutual friends are ordered by name (last name, then first name).
     * <p>
     * The network of the user (every friendship of a friend) comes from a single query and the
     * suggested users from a single {@code findByIds}. The friendships are turned into an adjacency
     * map (user to the set of their friends) with {@code flatMap} and {@code groupingBy}; the friends
     * of each friend are then flattened into one stream, the user and the current friends are
     * filtered out, and each remaining user is counted once per mutual friend.
     *
     * @param userId the id of the current user
     * @return the friend suggestions, in descending order of the number of mutual friends;
     *         an empty list if the user has no friends or no friend of a friend can be suggested
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     */
    public List<FriendSuggestion> getSuggestions(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("Id cannot be null");
        }
        List<Friendship> network = friendshipRepo.findNetwork(userId);

        Map<Long, Set<Long>> adjacency = network.stream()
                .flatMap(f -> Stream.of(
                        Map.entry(f.getLeftId(), f.getRightId()),
                        Map.entry(f.getRightId(), f.getLeftId())))
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));

        Set<Long> friends = adjacency.getOrDefault(userId, Set.of());

        Map<Long, Long> mutualCounts = friends.stream()
                .flatMap(f -> adjacency.get(f).stream())
                .filter(id -> !id.equals(userId) && !friends.contains(id))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        Map<Long, User> users = userRepo.findByIds(mutualCounts.keySet()).stream().collect(toMap(User::getId, Function.identity()));

        return mutualCounts.entrySet().stream()
                .map(e -> new FriendSuggestion(users.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(FriendSuggestion::mutualFriends).reversed()
                        .thenComparing(s -> s.user().getLastName())
                        .thenComparing(s -> s.user().getFirstName()))
                .collect(Collectors.toList());
    }

    /**
     * R4: the number of friend requests of a user (sent and received) for each status and
     * the number of new friendships of the user for each month.
     * <p>
     * The data comes from two queries, whatever the number of requests and friendships:
     * all the requests of the user and all the friendships of the user. The requests are
     * counted with {@code groupingBy(status, counting())}; the list then goes over every
     * value of {@link Status}, in declaration order, so a status without requests is still
     * present with a count of {@code 0}. The friendships are counted by the month of their
     * date with {@code groupingBy(YearMonth, TreeMap::new, counting())}, so the months come out
     * in chronological order; only the months with at least one new friendship are present.
     *
     * @param userId the id of the current user
     * @return the statistics of the user: one entry for each status (with {@code 0} for the
     *         statuses without requests) and one entry for each month with new friendships;
     *         the second list is empty if the user has no friends
     * @throws IllegalArgumentException if {@code userId} is {@code null}
     */
    public UserStatistics getUserStatistics(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("Id cannot be null");
        }

        List<CererePrietenie> requests = friendRequestRepo.findByUser(userId);
        List<Friendship> friendships = friendshipRepo.findByUser(userId);

        Map<Status, Long> statusCounts = requests.stream()
                .collect(Collectors.groupingBy(CererePrietenie::getStatus, Collectors.counting()));
        List<StatusCount> requestsByStatus = Arrays.stream(Status.values())
                .map(s -> new StatusCount(s, statusCounts.getOrDefault(s, 0L)))
                .collect(Collectors.toList());

        Map<YearMonth, Long> monthCounts = friendships.stream()
                .collect(Collectors.groupingBy(
                        f -> YearMonth.from(f.getDate()),
                        TreeMap::new,
                        Collectors.counting()
                ));

        List<MonthlyCount> friendsByMonth = monthCounts.entrySet().stream()
                .map(e -> new MonthlyCount(e.getKey(), e.getValue()))
                .collect(Collectors.toList());

        return new UserStatistics(requestsByStatus, friendsByMonth);
    }

    /**
     * Returns the id of the other user of a friendship.
     *
     * @param friendship a friendship of the user
     * @param userId     the id of the user
     * @return the id of the friend
     */
    private Long otherId(Friendship friendship, Long userId) {
        return friendship.getLeftId().equals(userId)
                ? friendship.getRightId()
                : friendship.getLeftId();
    }

    /**
     * Returns the id of the other user of a friend request: the receiver if the user sent it,
     * the sender if the user received it.
     *
     * @param request a request sent or received by the user
     * @param userId  the id of the user
     * @return the id of the other user
     */
    private Long otherId(CererePrietenie request, Long userId) {
        return request.getFromId().equals(userId)
                ? request.getToId()
                : request.getFromId();
    }
}
