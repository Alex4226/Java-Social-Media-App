package domain;

/**
 * The possible states of a friend request.
 * A request starts as {@link #PENDING} and is answered exactly once by its receiver,
 * becoming either {@link #APPROVED} or {@link #REJECTED}.
 */
public enum Status {
    /** The request was sent and has not been answered yet. */
    PENDING,
    /** The receiver accepted the request; a friendship was created. */
    APPROVED,
    /** The receiver declined the request. */
    REJECTED
}
