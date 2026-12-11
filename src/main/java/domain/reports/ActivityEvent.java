package domain.reports;

import domain.Status;
import domain.User;

import java.time.LocalDateTime;

/**
 * One line of the activity history report (R1): a friendship or a friend request
 * of the current user, at a given moment.
 *
 * @param date      when the friendship was created or the request was sent
 * @param type      the kind of event
 * @param otherUser the other user involved (the new friend, the receiver or the sender)
 * @param status    the status of the request; {@code null} for {@link ActivityType#FRIENDSHIP}
 */
public record ActivityEvent(LocalDateTime date, ActivityType type, User otherUser, Status status) {
}
