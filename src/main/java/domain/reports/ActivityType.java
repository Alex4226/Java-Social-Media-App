package domain.reports;

/**
 * Kind of event shown in the activity history report (R1).
 */
public enum ActivityType {
    /** A friendship of the user was created. */
    FRIENDSHIP,
    /** The user sent a friend request. */
    REQUEST_SENT,
    /** The user received a friend request. */
    REQUEST_RECEIVED
}
