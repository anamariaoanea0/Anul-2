package service;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.Friendship;
import domain.Tuple;
import domain.User;
import repository.Repository;
import util.observer.FriendRequestEvent;
import util.observer.Observable;
import util.observer.Observer;
import validator.ServiceException;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Service class for managing friend requests and notifying observers on changes.
 */
public class FriendRequestService implements Observable<FriendRequestEvent> {
    private final Repository<Long, User> userRepo;
    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepo;
    private final Repository<Long, FriendRequest> requestRepo;
    private final FriendshipService friendshipService;
    private final List<Observer<FriendRequestEvent>> observers = new CopyOnWriteArrayList<>();

    /**
     * Constructs a new FriendRequestService.
     *
     * @param userRepo repository for users
     * @param friendshipRepo repository for friendships
     * @param requestRepo repository for friend requests
     * @param friendshipService service used to create friendships upon approval
     */
    public FriendRequestService(Repository<Long, User> userRepo, Repository<Tuple<Long, Long>, Friendship> friendshipRepo, Repository<Long, FriendRequest> requestRepo, FriendshipService friendshipService) {
        this.userRepo = userRepo;
        this.friendshipRepo = friendshipRepo;
        this.requestRepo = requestRepo;
        this.friendshipService = friendshipService;
    }

    /**
     * Sends a new friend request from one user to another.
     *
     * @param fromId the ID of the sender
     * @param toId the ID of the recipient
     * @throws IllegalArgumentException if sender or recipient ID is null
     * @throws ServiceException if users do not exist, are the same user, are already friends, or a PENDING request already exists between them
     */
    public void sendRequest(Long fromId, Long toId) {
        if (fromId == null || toId == null) {
            throw new IllegalArgumentException("Sender and recipient IDs cannot be null!");
        }
        if (fromId.equals(toId)) {
            throw new ServiceException("You cannot send a friend request to yourself!");
        }
        userRepo.findOne(fromId)
                .orElseThrow(() -> new ServiceException("Sender user does not exist!"));
        userRepo.findOne(toId)
                .orElseThrow(() -> new ServiceException("Recipient user does not exist!"));

        Tuple<Long, Long> friendshipId = new Tuple<>(Math.min(fromId, toId), Math.max(fromId, toId));
        if (friendshipRepo.findOne(friendshipId).isPresent()) {
            throw new ServiceException("You are already friends with this user!");
        }

        boolean pendingExists = StreamSupport.stream(requestRepo.findAll().spliterator(), false)
                .anyMatch(r -> r.getStatus() == FriendRequestStatus.PENDING &&
                        ((r.getFrom().equals(fromId) && r.getTo().equals(toId)) ||
                                (r.getFrom().equals(toId) && r.getTo().equals(fromId))));

        if (pendingExists) {
            throw new ServiceException("A pending friend request already exists between these users!");
        }

        FriendRequest request = new FriendRequest(fromId, toId);
        requestRepo.save(request);
        notifyObservers(new FriendRequestEvent(FriendRequestEvent.Type.SENT, request));
    }

    /**
     * Responds to a pending friend request (accept or reject).
     *
     * @param requestId the ID of the friend request
     * @param responderId the ID of the user attempting to respond (must be the recipient)
     * @param accept true to approve the request, false to reject it
     * @throws IllegalArgumentException if requestId or responderId is null
     * @throws ServiceException if the request does not exist, responder is not the recipient, or the request was already answered
     */
    public void respondToRequest(Long requestId, Long responderId, boolean accept) {
        if (requestId == null || responderId == null) {
            throw new IllegalArgumentException("Request ID and responder ID cannot be null!");
        }

        FriendRequest request = requestRepo.findOne(requestId)
                .orElseThrow(() -> new ServiceException("Friend request does not exist!"));

        if (!request.getTo().equals(responderId)) {
            throw new ServiceException("Only the recipient can respond to this friend request!");
        }

        if (request.getStatus() != FriendRequestStatus.PENDING) {
            throw new ServiceException("This friend request has already been responded to!");
        }

        request.setStatus(accept ? FriendRequestStatus.APPROVED : FriendRequestStatus.REJECTED);
        requestRepo.update(request);

        if (accept) {
            friendshipService.addFriendship(request.getFrom(), request.getTo());
        }

        FriendRequestEvent.Type eventType = accept ? FriendRequestEvent.Type.APPROVED : FriendRequestEvent.Type.REJECTED;
        notifyObservers(new FriendRequestEvent(eventType, request));
    }

    /**
     * Retrieves all friend requests received by a specific user.
     *
     * @param userId the ID of the recipient user
     * @return a list of received FriendRequest entities
     * @throws IllegalArgumentException if userId is null
     */
    public List<FriendRequest> getReceivedRequests(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null!");
        }
        return StreamSupport.stream(requestRepo.findAll().spliterator(), false)
                .filter(r -> r.getTo().equals(userId))
                .collect(Collectors.toList());
    }

    /**
     * Registers a new observer to receive notifications when network data changes.
     *
     * @param observer the observer to add
     */
    @Override
    public void addObserver(Observer<FriendRequestEvent> observer) {
        observers.add(observer);
    }

    /**
     * Unregisters an existing observer so it no longer receives notifications.
     *
     * @param observer the observer to remove
     */
    @Override
    public void removeObserver(Observer<FriendRequestEvent> observer) {
        observers.remove(observer);
    }

    /**
     * Notifies all registered observers about a network change event.
     *
     * @param event the event describing the change
     */
    @Override
    public void notifyObservers(FriendRequestEvent event) {
        observers.forEach(observer -> observer.update(event));
    }
}