package controller;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import domain.User;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import service.FriendRequestService;
import service.FriendshipService;
import service.MessageService;
import service.UserService;
import util.observer.FriendRequestEvent;
import util.observer.NetworkChangeEvent;
import util.observer.Observer;

import java.util.List;

/**
 * Controller for an individual authenticated user's window.
 * Listens for friend request and friendship events relevant to this user and unregisters on close.
 */
public class UserWindowController implements Observer<FriendRequestEvent> {

    @FXML
    private Label headerLabel;

    @FXML
    private Tab requestsTabHeader;

    @FXML
    private FriendsController friendsTabController;

    @FXML
    private FriendRequestsController requestsTabController;

    @FXML
    private ChatController chatTabController;

    private User loggedUser;
    private FriendshipService friendshipService;
    private FriendRequestService friendRequestService;

    private final Observer<NetworkChangeEvent> friendshipObserver = event -> Platform.runLater(() -> {
        friendsTabController.refresh();
        chatTabController.refreshFriendsList();
    });

    /**
     * Initializes the user window with the logged-in user and application services.
     *
     * @param user the authenticated User
     * @param userService service for user operations
     * @param friendshipService service for friendship operations
     * @param friendRequestService service for friend request operations
     * @param messageService service for chat messaging
     */
    public void init(User user, UserService userService, FriendshipService friendshipService, FriendRequestService friendRequestService, MessageService messageService) {
        this.loggedUser = user;
        this.friendshipService = friendshipService;
        this.friendRequestService = friendRequestService;

        headerLabel.setText(user.getFirstName() + " " + user.getLastName() + " (@" + user.getUsername() + ")");

        friendsTabController.setService(friendshipService);
        friendsTabController.setActiveUser(user);

        requestsTabController.setServices(userService, friendRequestService);
        requestsTabController.setActiveUser(user);

        chatTabController.init(user, friendshipService, messageService);

        updatePendingRequestsBadge();

        friendRequestService.addObserver(this);
        friendshipService.addObserver(friendshipObserver);
    }

    /**
     * Updates the Friend Requests tab title with the number of pending requests (e.g., "New Requests (2)").
     */
    private void updatePendingRequestsBadge() {
        List<FriendRequest> received = friendRequestService.getReceivedRequests(loggedUser.getId());
        long pendingCount = received.stream()
                .filter(r -> r.getStatus() == FriendRequestStatus.PENDING)
                .count();
        if (pendingCount > 0) {
            requestsTabHeader.setText("New Requests (" + pendingCount + ")");
        } else {
            requestsTabHeader.setText("Friend Requests");
        }
    }

    /**
     * Handles typed FriendRequestEvent notifications, reacting only if the logged user is involved.
     *
     * @param event the FriendRequestEvent
     */
    @Override
    public void update(FriendRequestEvent event) {
        FriendRequest req = event.getFriendRequest();
        Long myId = loggedUser.getId();
        boolean isSender = req.getFrom().equals(myId);
        boolean isRecipient = req.getTo().equals(myId);

        if (!isSender && !isRecipient) {
            return;
        }

        Platform.runLater(() -> {
            if (isRecipient) {
                requestsTabController.refresh();
                updatePendingRequestsBadge();
            }
            if (event.getType() == FriendRequestEvent.Type.APPROVED) {
                friendsTabController.refresh();
                chatTabController.refreshFriendsList();
            }
        });
    }

    /**
     * Unregisters all observers associated with this window when it is closed.
     */
    public void cleanup() {
        if (friendRequestService != null) {
            friendRequestService.removeObserver(this);
        }
        if (friendshipService != null) {
            friendshipService.removeObserver(friendshipObserver);
        }
        if (chatTabController != null) {
            chatTabController.cleanup();
        }
    }
}