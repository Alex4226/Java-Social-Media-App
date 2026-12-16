package service;

import domain.Message;
import domain.User;
import repository.MessageDbRepository;
import utils.events.MessageEvent;
import utils.observer.Observable;
import utils.observer.Observer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Service for the chat: sends messages and reads conversations.
 * <p>
 * All the rules of the chat are checked here, not in the GUI:
 * a message goes only to friends of the sender, its text is not empty,
 * and a reply is allowed only to a message the sender received.
 * <p>
 * After a message is saved, the observers (the open user windows) receive a {@link MessageEvent}.
 * The observers are kept in a {@link CopyOnWriteArrayList}, because messages are sent from
 * other threads while windows add or remove observers on the JavaFX thread.
 */
public class MessageService implements Observable<MessageEvent> {
    private final MessageDbRepository messageRepo;
    private final SocialNetworkService socialService;
    private final List<Observer<MessageEvent>> observers = new CopyOnWriteArrayList<>();

    /**
     * Creates the service.
     *
     * @param messageRepo   the repository that stores the messages
     * @param socialService the service used to check friendships
     */
    public MessageService(MessageDbRepository messageRepo, SocialNetworkService socialService) {
        this.messageRepo = messageRepo;
        this.socialService = socialService;
    }

    /**
     * Registers an observer that is notified about every sent message.
     *
     * @param o the observer to add
     * @return {@code true} if the observer was added
     */
    @Override
    public boolean addObserver(Observer<MessageEvent> o) {
        return observers.add(o);
    }

    /**
     * Removes a registered observer.
     *
     * @param o the observer to remove
     * @return {@code true} if the observer was registered
     */
    @Override
    public boolean removeObserver(Observer<MessageEvent> o) {
        return observers.remove(o);
    }

    /**
     * Sends an event to all registered observers.
     *
     * @param event the sent message
     */
    @Override
    public void notifyObservers(MessageEvent event) {
        observers.stream().forEach(o -> o.update(event));
    }

    /**
     * Checks the rules of the chat and saves a new message, dated now, then notifies the observers.
     * <p>
     * A receiver chosen twice gets the message only once.
     *
     * @param from  the sender
     * @param to    the receivers; each of them must be a friend of the sender
     * @param text  the text of the message; must not be empty (spaces at the ends are removed)
     * @param reply the message this one replies to, or {@code null} for a new message;
     *              it must be a message received by the sender
     * @return the saved message, with its id set
     * @throws IllegalArgumentException if a rule is broken (the message explains which one)
     * @throws repository.exceptions.RepositoryException if a database error occurs
     */
    public Message sendMessage(User from, List<User> to, String text, Message reply) {
        if (to == null || to.isEmpty()) {
            throw new IllegalArgumentException("Alegeti cel putin un destinatar!");
        }
        List<User> receivers = to.stream().distinct().toList();

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Mesajul nu poate fi gol!");
        }

        for (User receiver : receivers) {
            if (!socialService.areFriends(from.getId(), receiver.getId())) {
                throw new IllegalArgumentException(receiver.getFirstName() + " " + receiver.getLastName() + " nu este prietenul tau!");
            }
        }

        if (reply != null && !messageRepo.isRecipient(reply.getId(), from.getId())) {
            throw new IllegalArgumentException("Poti raspunde doar la un mesaj primit!");
        }

        Message message = new Message(null, from, receivers, text.trim(), LocalDateTime.now(), reply);
        Message saved = messageRepo.save(message);
        notifyObservers(new MessageEvent(saved));
        return saved;
    }

    /**
     * Returns the conversation between two users, oldest message first, read with a single query.
     *
     * @param userId   the id of one user (usually the logged-in user)
     * @param friendId the id of the other user
     * @return the messages sent by one of them to the other
     * @throws IllegalArgumentException if an id is {@code null}
     * @throws repository.exceptions.RepositoryException if a database error occurs
     */
    public List<Message> getConversation(Long userId, Long friendId) {
        return messageRepo.findConversation(userId, friendId);
    }
}
