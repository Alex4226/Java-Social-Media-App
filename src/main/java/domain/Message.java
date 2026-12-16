package domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A chat message sent by one user to one or more of their friends.
 * <p>
 * A message can be a reply to an earlier message; for a new message the reply is {@code null}.
 * The id is {@code null} until the message is saved in the database.
 */
public class Message extends Entity<Long> {
    private final User from;
    private final List<User> to;
    private final String text;
    private final LocalDateTime date;
    private final Message reply;

    /**
     * Creates a message.
     *
     * @param id    the id of the message, or {@code null} if it is not saved yet
     * @param from  the sender
     * @param to    the receivers (at least one)
     * @param text  the text of the message
     * @param date  the moment the message was sent
     * @param reply the message this one replies to, or {@code null} for a new message
     */
    public Message(Long id, User from, List<User> to, String text, LocalDateTime date, Message reply) {
        super(id);
        this.from = from;
        this.to = List.copyOf(to);
        this.text = text;
        this.date = date;
        this.reply = reply;
    }

    /**
     * Returns the sender of the message.
     *
     * @return the sender
     */
    public User getFrom() {
        return from;
    }

    /**
     * Returns the receivers of the message.
     *
     * @return an unmodifiable list with the receivers
     */
    public List<User> getTo() {
        return to;
    }

    /**
     * Returns the text of the message.
     *
     * @return the text
     */
    public String getText() {
        return text;
    }

    /**
     * Returns the moment the message was sent.
     *
     * @return the sending date and time
     */
    public LocalDateTime getDate() {
        return date;
    }

    /**
     * Returns the message this one replies to.
     *
     * @return the replied message, or {@code null} for a new message
     */
    public Message getReply() {
        return reply;
    }

    @Override
    public String toString() {
        return "Message{id=" + getId() + ", from=" + getFrom().getFirstName() + ", to=" + to + ", text='" + getText() + "', reply=" + (reply == null ? null : reply.getId()) + "}";
    }
}
