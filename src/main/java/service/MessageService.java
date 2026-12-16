package service;

import domain.Message;
import domain.User;
import repository.MessageDbRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service for the chat: sends messages and reads conversations.
 * <p>
 * All the rules of the chat are checked here, not in the GUI:
 * a message goes only to friends of the sender, its text is not empty,
 * and a reply is allowed only to a message the sender received.
 */
public class MessageService {
    private final MessageDbRepository messageRepo;
    private final SocialNetworkService socialService;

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
     * Checks the rules of the chat and saves a new message, dated now.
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
        return messageRepo.save(message);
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
