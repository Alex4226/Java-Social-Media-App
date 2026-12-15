package domain.reports;

import domain.Status;

/**
 * Number of friend requests of the current user that have a given status (R4).
 *
 * @param status the request status
 * @param count  the number of requests with that status
 */
public record StatusCount(Status status, long count) {
}
