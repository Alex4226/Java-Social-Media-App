package utils.events;

import domain.Message;

/**
 * Event sent by the {@link service.MessageService} after a message was saved.
 * <p>
 * Every open user window receives it and decides by itself whether the message concerns it
 * (its user is the sender or one of the receivers).
 */
public class MessageEvent implements Event {
    private final Message message;

    /**
     * Creates the event for a message that was just sent.
     *
     * @param message the saved message, with its id set
     */
    public MessageEvent(Message message) {
        this.message = message;
    }

    /**
     * Returns the message that was sent.
     *
     * @return the sent message
     */
    public Message getMessage() {
        return message;
    }
}
