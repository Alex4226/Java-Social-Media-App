package service;

import domain.CererePrietenie;
import domain.Friendship;
import domain.Status;
import domain.Tuple;
import domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.FriendRequestRepository;
import repository.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link FriendRequestService}.
 * <p>
 * All the repositories are Mockito mocks, so no database is used: the friend request
 * repository is used directly by the service, while the user and friendship repositories
 * are used through a real {@link SocialNetworkService} built on top of them.
 */
@ExtendWith(MockitoExtension.class)
class FriendRequestServiceTest {
    @Mock
    private FriendRequestRepository requestRepo;

    @Mock
    private Repository<Long, User> userRepo;

    @Mock
    private Repository<Tuple<Long, Long>, Friendship> friendshipRepo;

    private FriendRequestService requestService;
    private User ana;
    private User bogdan;

    /**
     * Creates fresh users and services before every test; the mocks are created
     * by {@link MockitoExtension} and have no stubbing yet.
     */
    @BeforeEach
    void setUp() {
        ana = new User(1L, "Ana", "Popescu", "ana@test.ro");
        bogdan = new User(2L, "Bogdan", "Ionescu", "bogdan@test.ro");

        SocialNetworkService socialService = new SocialNetworkService(userRepo, friendshipRepo);
        requestService = new FriendRequestService(requestRepo, socialService);
    }

    /**
     * A user cannot send a friend request to himself, and nothing is saved.
     */
    @Test
    void sendRequestToSelfThrows() {
        when(userRepo.find(1L)).thenReturn(Optional.of(ana));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> requestService.sendRequest(1L, 1L));

        assertEquals("Cannot send to yourself", ex.getMessage());

        verify(requestRepo, never()).add(any(CererePrietenie.class));
    }

    /**
     * A second request cannot be sent while a pending one exists between the same two users,
     * and nothing is saved.
     */
    @Test
    void sendDuplicatePendingRequestThrows() {
        when(userRepo.find(1L)).thenReturn(Optional.of(ana));
        when(userRepo.find(2L)).thenReturn(Optional.of(bogdan));

        when(requestRepo.existsPendingBetween(1L, 2L)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> requestService.sendRequest(1L, 2L));

        assertEquals("There is a request already pending", ex.getMessage());

        verify(requestRepo, never()).add(any(CererePrietenie.class));
    }

    /**
     * Accepting a pending request makes it APPROVED, saves the friendship between
     * the two users and updates the request.
     */
    @Test
    void acceptRequestApprovesAndSavesFriendship() {
        CererePrietenie request = new CererePrietenie(10L, 1L, 2L, Status.PENDING, LocalDateTime.now());

        when(requestRepo.find(10L)).thenReturn(Optional.of(request));

        when(userRepo.find(1L)).thenReturn(Optional.of(ana));
        when(userRepo.find(2L)).thenReturn(Optional.of(bogdan));

        requestService.acceptRequest(10L, 2L);

        assertEquals(Status.APPROVED, request.getStatus());

        verify(friendshipRepo).add(argThat(f -> f.getLeftId().equals(1L) && f.getRightId().equals(2L)));

        verify(requestRepo).update(request);
    }

    /**
     * Rejecting a pending request makes it REJECTED, updates the request
     * and does not save any friendship.
     */
    @Test
    void rejectRequestRejectsWithoutFriendship() {
        CererePrietenie request = new CererePrietenie(10L, 1L, 2L, Status.PENDING, LocalDateTime.now());

        when(requestRepo.find(10L)).thenReturn(Optional.of(request));

        requestService.rejectRequest(10L, 2L);

        assertEquals(Status.REJECTED, request.getStatus());

        verify(friendshipRepo, never()).add(any(Friendship.class));

        verify(requestRepo).update(request);
    }

    /**
     * A valid request between two users who are not friends is saved as PENDING
     * and returned by the service.
     */
    @Test
    void sendValidRequestSavesPendingRequest() {
        when(userRepo.find(1L)).thenReturn(Optional.of(ana));
        when(userRepo.find(2L)).thenReturn(Optional.of(bogdan));

        CererePrietenie sent = requestService.sendRequest(1L, 2L);

        assertEquals(1L, sent.getFromId());
        assertEquals(2L, sent.getToId());
        assertEquals(Status.PENDING, sent.getStatus());
        verify(requestRepo).add(sent);
    }

    /**
     * A request cannot be sent to a user who is already a friend, and nothing is saved.
     */
    @Test
    void sendRequestToFriendThrows() {
        when(userRepo.find(1L)).thenReturn(Optional.of(ana));
        when(userRepo.find(2L)).thenReturn(Optional.of(bogdan));
        when(friendshipRepo.find(new Tuple<>(1L, 2L)))
                .thenReturn(Optional.of(new Friendship(new Tuple<>(1L, 2L))));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> requestService.sendRequest(1L, 2L));

        assertEquals("Users are already friends", ex.getMessage());
        verify(requestRepo, never()).add(any(CererePrietenie.class));
    }

    /**
     * Only the receiver can answer a request: another user gets an exception
     * and the request stays PENDING, with no friendship saved.
     */
    @Test
    void acceptRequestByOtherUserThrows() {
        CererePrietenie request = new CererePrietenie(10L, 1L, 2L, Status.PENDING, LocalDateTime.now());
        when(requestRepo.find(10L)).thenReturn(Optional.of(request));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> requestService.acceptRequest(10L, 3L));

        assertEquals("The request is not for the right user", ex.getMessage());
        assertEquals(Status.PENDING, request.getStatus());
        verify(friendshipRepo, never()).add(any(Friendship.class));
        verify(requestRepo, never()).update(any(CererePrietenie.class));
    }

    /**
     * A request that was already answered cannot be answered again,
     * so it keeps its status and nothing is saved.
     */
    @Test
    void acceptAlreadyAnsweredRequestThrows() {
        CererePrietenie request = new CererePrietenie(10L, 1L, 2L, Status.REJECTED, LocalDateTime.now());
        when(requestRepo.find(10L)).thenReturn(Optional.of(request));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> requestService.acceptRequest(10L, 2L));

        assertEquals("Request already solved", ex.getMessage());
        assertEquals(Status.REJECTED, request.getStatus());
        verify(friendshipRepo, never()).add(any(Friendship.class));
        verify(requestRepo, never()).update(any(CererePrietenie.class));
    }
}
