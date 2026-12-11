package domain.reports;

import java.util.List;

/**
 * Result of the statistics report (R4) for the current user.
 *
 * @param requestsByStatus   the number of friend requests (sent and received) for each status
 * @param friendshipsByMonth the number of new friendships for each month, in chronological order
 */
public record UserStatistics(List<StatusCount> requestsByStatus, List<MonthlyCount> friendshipsByMonth) {
}
