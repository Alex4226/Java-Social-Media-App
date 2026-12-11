package domain.reports;

import domain.User;

/**
 * One line of the top users report (R2).
 *
 * @param user        the user
 * @param friendCount the number of friends of the user
 */
public record UserStat(User user, long friendCount) {
}
