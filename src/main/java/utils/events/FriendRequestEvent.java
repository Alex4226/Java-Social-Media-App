package utils.events;

import domain.CererePrietenie;

/**
 * Event sent by the {@link service.FriendRequestService} after a friend request was sent or answered.
 * <p>
 * The receiver of the request is interested in {@link FriendRequestEventType#NEW},
 * the sender in {@link FriendRequestEventType#ACCEPTED} (a new friend).
 */
public class FriendRequestEvent implements Event {
    private final FriendRequestEventType type;
    private final CererePrietenie request;

    /**
     * Creates the event.
     *
     * @param type    what happened to the request
     * @param request the request, with its status after the change
     */
    public FriendRequestEvent(FriendRequestEventType type, CererePrietenie request) {
        this.type = type;
        this.request = request;
    }

    /**
     * Returns what happened to the request.
     *
     * @return the kind of event
     */
    public FriendRequestEventType getType() {
        return type;
    }

    /**
     * Returns the request the event is about.
     *
     * @return the friend request
     */
    public CererePrietenie getRequest() {
        return request;
    }
}
