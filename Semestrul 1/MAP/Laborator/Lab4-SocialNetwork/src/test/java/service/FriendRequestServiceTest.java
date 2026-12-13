package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.Tuple;
import domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import repository.Repository;
import validator.ServiceException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for FriendRequestService using JUnit 5 and Mockito.
 */
@ExtendWith(MockitoExtension.class)
class FriendRequestServiceTest {

    @Mock
    private Repository<Long, User> userRepo;

    @Mock
    private Repository<Tuple<Long, Long>, Friendship> friendshipRepo;

    @Mock
    private Repository<Long, FriendRequest> requestRepo;

    private FriendRequestService friendRequestService;

    @BeforeEach
    void setUp() {
        FriendshipService friendshipService = new FriendshipService(userRepo, friendshipRepo);
        friendRequestService = new FriendRequestService(userRepo, friendshipRepo, requestRepo, friendshipService);
    }

    /**
     * Test 1: Sending a friend request to oneself must throw ServiceException
     * and never save anything in the repository.
     */
    @Test
    void sendRequest_toSelf_throwsException() {
        assertThrows(ServiceException.class, () -> friendRequestService.sendRequest(1L, 1L));

        verify(requestRepo, never()).save(any());
    }

    /**
     * Test 2: Sending a duplicate PENDING friend request between the same two users
     * must throw ServiceException.
     */
    @Test
    void sendRequest_duplicatePending_throwsException() {
        User user1 = new User(1L, "Ioana", "Popescu", 22);
        User user2 = new User(2L, "Mihai", "Ionescu", 24);
        FriendRequest existingPending = new FriendRequest(10L, 1L, 2L, FriendRequestStatus.PENDING, LocalDateTime.now());

        when(userRepo.findOne(1L)).thenReturn(Optional.of(user1));
        when(userRepo.findOne(2L)).thenReturn(Optional.of(user2));
        when(friendshipRepo.findOne(new Tuple<>(1L, 2L))).thenReturn(Optional.empty());
        when(requestRepo.findAll()).thenReturn(List.of(existingPending));

        assertThrows(ServiceException.class, () -> friendRequestService.sendRequest(1L, 2L));

        verify(requestRepo, never()).save(any());
    }

    /**
     * Test 3: Accepting a PENDING friend request updates its status to APPROVED
     * and saves the newly created friendship in friendshipRepo.
     */
    @Test
    void respondToRequest_accept_updatesStatusAndSavesFriendship() {
        User sender = new User(1L, "Ioana", "Popescu", 22);
        User recipient = new User(2L, "Mihai", "Ionescu", 24);
        FriendRequest pendingRequest = new FriendRequest(10L, 1L, 2L, FriendRequestStatus.PENDING, LocalDateTime.now());

        when(requestRepo.findOne(10L)).thenReturn(Optional.of(pendingRequest));
        when(userRepo.findOne(1L)).thenReturn(Optional.of(sender));
        when(userRepo.findOne(2L)).thenReturn(Optional.of(recipient));
        when(friendshipRepo.save(any(Friendship.class))).thenReturn(Optional.empty());

        friendRequestService.respondToRequest(10L, 2L, true);

        assertEquals(FriendRequestStatus.APPROVED, pendingRequest.getStatus());
        verify(requestRepo).update(pendingRequest);
        verify(friendshipRepo).save(any(Friendship.class));
    }

    /**
     * Test 4: Rejecting a PENDING friend request updates its status to REJECTED
     * and never saves a friendship in friendshipRepo.
     */
    @Test
    void respondToRequest_reject_updatesStatusAndNeverSavesFriendship() {
        FriendRequest pendingRequest = new FriendRequest(10L, 1L, 2L, FriendRequestStatus.PENDING, LocalDateTime.now());

        when(requestRepo.findOne(10L)).thenReturn(Optional.of(pendingRequest));

        friendRequestService.respondToRequest(10L, 2L, false);

        assertEquals(FriendRequestStatus.REJECTED, pendingRequest.getStatus());
        verify(requestRepo).update(pendingRequest);
        verify(friendshipRepo, never()).save(any());
    }
}