package controller;

import domain.User;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import service.FriendRequestService;
import service.FriendshipService;
import service.RaportService;
import service.UserService;
import util.observer.NetworkChangeEvent;
import util.observer.Observer;
import validator.ServiceException;

/**
 * Main GUI coordinator controller.
 * Delegates table and action logic to dedicated sub-controllers and synchronizes views on network updates.
 */
public class MainController implements Observer<NetworkChangeEvent> {

    @FXML
    private Label selectedUserLabel;

    @FXML
    private TabPane detailsTabPane;

    @FXML
    private UsersController usersPaneController;

    @FXML
    private FriendsController friendsTabController;

    @FXML
    private FriendRequestsController requestsTabController;

    @FXML
    private ReportsController reportsTabController;

    private UserService userService;
    private User activeUser;

    /**
     * Injects application services into sub-controllers and registers as a network observer.
     *
     * @param userService          service for user operations
     * @param friendshipService    service for friendship operations
     * @param friendRequestService service for friend request operations
     * @param raportService        service for generating user reports and statistics
     */
    public void setServices(UserService userService,
                            FriendshipService friendshipService,
                            FriendRequestService friendRequestService,
                            RaportService raportService) {
        this.userService = userService;

        usersPaneController.setService(userService, this::handleUserSelected);
        friendsTabController.setService(friendshipService);
        requestsTabController.setServices(userService, friendRequestService);
        reportsTabController.setService(raportService);

        userService.addObserver(this);
        friendshipService.addObserver(this);
        friendRequestService.addObserver(this);
    }

    /**
     * Updates the currently selected active user and refreshes the detail panels.
     *
     * @param selectedUser the user selected in the users table
     */
    private void handleUserSelected(User selectedUser) {
        this.activeUser = selectedUser;
        updateActiveUserPanels();
    }

    /**
     * Updates the header label, enables or disables the details tab pane, and propagates the active user to sub-controllers.
     */
    private void updateActiveUserPanels() {
        if (activeUser == null) {
            selectedUserLabel.setText("Selected user: None (select a user from the table)");
            detailsTabPane.setDisable(true);
        } else {
            selectedUserLabel.setText("Selected user: " + activeUser.getFirstName() + " " + activeUser.getLastName() + " (ID: " + activeUser.getId() + ")");
            detailsTabPane.setDisable(false);
        }
        friendsTabController.setActiveUser(activeUser);
        requestsTabController.setActiveUser(activeUser);
        reportsTabController.setActiveUser(activeUser);
    }

    /**
     * Re-validates the active user and refreshes all sub-controller views whenever a network change event occurs.
     *
     * @param event the network change event
     */
    @Override
    public void update(NetworkChangeEvent event) {
        if (activeUser != null) {
            try {
                activeUser = userService.getUser(activeUser.getId());
            } catch (ServiceException e) {
                activeUser = null;
            }
        }
        usersPaneController.refresh(activeUser);
        updateActiveUserPanels();
    }
}