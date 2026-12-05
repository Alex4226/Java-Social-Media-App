package service;

import domain.CererePrietenie;
import domain.Status;
import repository.Repository;
import utils.events.ChangeEventType;
import utils.events.EntityChangeEvent;
import utils.observer.Observable;
import utils.observer.Observer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Service for friend requests: sending them, answering them and listing the pending ones.
 * It enforces the friend request rules and notifies its observers after every change.
 * Users and friendships are handled through {@link SocialNetworkService}.
 */
public class FriendRequestService implements Observable<EntityChangeEvent<CererePrietenie>> {
    private final Repository<Long, CererePrietenie> repo;
    private final SocialNetworkService service;
    private final List<Observer<EntityChangeEvent<CererePrietenie>>> observers = new ArrayList<>();

    /**
     * Creates the service.
     *
     * @param repo    the repository where friend requests are stored
     * @param service the service used to find users and to save friendships
     */
    public FriendRequestService(Repository<Long, CererePrietenie> repo, SocialNetworkService service) {
        this.repo = repo;
        this.service = service;
    }

    /**
     * Registers an observer that is notified when a request is added or answered.
     *
     * @param o the observer to add
     * @return {@code true} if the observer was added
     */
    @Override
    public boolean addObserver(Observer<EntityChangeEvent<CererePrietenie>> o) {
        return observers.add(o);
    }

    /**
     * Removes a registered observer.
     *
     * @param o the observer to remove
     * @return {@code true} if the observer was registered
     */
    @Override
    public boolean removeObserver(Observer<EntityChangeEvent<CererePrietenie>> o) {
        return observers.remove(o);
    }

    /**
     * Sends an event to all registered observers.
     *
     * @param event the change that happened
     */
    @Override
    public void notifyObservers(EntityChangeEvent<CererePrietenie> event) {
        observers.forEach((elem) -> elem.update(event));
    }

    /**
     * Sends a friend request from one user to another. The request is saved with status
     * {@link Status#PENDING} and observers receive an {@code ADD} event.
     *
     * @param fromId the id of the sender
     * @param toId   the id of the receiver
     * @return the saved request, with its generated id
     * @throws IllegalArgumentException if an id is {@code null}, a user does not exist,
     *                                  the users are the same, they are already friends,
     *                                  or a pending request between them exists in either direction
     */
    public CererePrietenie sendRequest(Long fromId, Long toId) {
        if (fromId == null || toId == null) {
            throw new IllegalArgumentException("Ids cannot be null");
        }

        service.findUser(fromId).orElseThrow(() -> new IllegalArgumentException("Cannot find user with id " + fromId));
        service.findUser(toId).orElseThrow(() -> new IllegalArgumentException("Cannot find user with id " + toId));

        if (fromId.equals(toId)) {
            throw new IllegalArgumentException("Cannot send to yourself");
        }

        if (service.areFriends(fromId, toId)) {
            throw new IllegalArgumentException("Users are already friends");
        }

        boolean hasPendingRequest = !repo.findAll(request ->
                request.getStatus() == Status.PENDING
                        && ((Objects.equals(request.getFromId(), fromId)
                        && Objects.equals(request.getToId(), toId))
                        || (Objects.equals(request.getFromId(), toId)
                        && Objects.equals(request.getToId(), fromId)))
        ).isEmpty();
        if (hasPendingRequest) {
            throw new IllegalArgumentException("There is a request already pending");
        }

        CererePrietenie cerere = new CererePrietenie(fromId, toId);
        repo.add(cerere);

        notifyObservers(new EntityChangeEvent<>(ChangeEventType.ADD, cerere));

        return cerere;
    }

    /**
     * Answers a pending friend request. The friendship is saved first (for an approval),
     * so a failure there leaves the request {@link Status#PENDING}.
     * Observers receive an {@code UPDATE} event.
     *
     * @param requestId the id of the request
     * @param userId    the id of the user who answers; must be the receiver
     * @param newStatus {@link Status#APPROVED} or {@link Status#REJECTED}
     * @throws IllegalArgumentException if the request does not exist, the user is not its receiver,
     *                                  or the request was already answered
     */
    private void answerRequest(Long requestId, Long userId, Status newStatus) {
        Optional<CererePrietenie> cerere = repo.find(requestId);

        CererePrietenie request = cerere.orElseThrow(() -> new IllegalArgumentException("Cannot find request"));

        if (!Objects.equals(request.getToId(), userId)) {
            throw new IllegalArgumentException("The request is not for the right user");
        }

        if (request.getStatus() != Status.PENDING) {
            throw new IllegalArgumentException("Request already solved");
        }

        if (newStatus == Status.APPROVED) {
            service.addFriendship(request.getFromId(), request.getToId());
        }

        request.setStatus(newStatus);
        repo.update(request);

        notifyObservers(new EntityChangeEvent<>(ChangeEventType.UPDATE, request));
    }

    /**
     * Accepts a pending friend request and saves the friendship between the two users.
     *
     * @param requestId the id of the request
     * @param userId    the id of the user who accepts; must be the receiver
     * @throws IllegalArgumentException if the request cannot be answered by this user
     */
    public void acceptRequest(Long requestId, Long userId) {
        answerRequest(requestId, userId, Status.APPROVED);
    }

    /**
     * Rejects a pending friend request.
     *
     * @param requestId the id of the request
     * @param userId    the id of the user who rejects; must be the receiver
     * @throws IllegalArgumentException if the request cannot be answered by this user
     */
    public void rejectRequest(Long requestId, Long userId) {
        answerRequest(requestId, userId, Status.REJECTED);
    }

    /**
     * Returns the requests received by a user that are still {@link Status#PENDING}.
     *
     * @param userId the id of the receiver
     * @return the pending requests sent to this user
     */
    public List<CererePrietenie> getPendingRequestsFor(Long userId) {
        return repo.findAll(request ->
                request.getStatus() == Status.PENDING
                        && Objects.equals(request.getToId(), userId)
        );
    }
}
