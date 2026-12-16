package utils.events;

/**
 * What happened to a friend request.
 */
public enum FriendRequestEventType {
    /** A new request was sent; it is pending. */
    NEW,
    /** The receiver accepted the request; the two users are now friends. */
    ACCEPTED,
    /** The receiver rejected the request. */
    REJECTED
}
