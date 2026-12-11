package domain.reports;

import domain.User;

/**
 * One line of the friend suggestions report (R3): a friend of a friend
 * who is not yet a friend of the current user.
 *
 * @param user          the suggested user
 * @param mutualFriends the number of friends the suggested user has in common with the current user
 */
public record FriendSuggestion(User user, long mutualFriends) {
}
