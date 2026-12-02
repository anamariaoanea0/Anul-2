package controller;

import domain.FriendRequest;
import domain.User;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.StringConverter;
import service.FriendRequestService;
import service.UserService;
import validator.RepositoryException;
import validator.ServiceException;
import validator.ValidationException;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller responsible for sending friend requests and accepting/rejecting received requests.
 */
public class FriendRequestsController {

    @FXML
    private ComboBox<User> sendRequestComboBox;
    @FXML
    private TableView<FriendRequest> requestsTable;
    @FXML
    private TableColumn<FriendRequest, Long> reqIdColumn;
    @FXML
    private TableColumn<FriendRequest, String> reqFromColumn;
    @FXML
    private TableColumn<FriendRequest, String> reqStatusColumn;
    @FXML
    private TableColumn<FriendRequest, String> reqDateColumn;

    private UserService userService;
    private FriendRequestService friendRequestService;
    private User activeUser;

    private final ObservableList<FriendRequest> requestsModel = FXCollections.observableArrayList();
    private final ObservableList<User> allUsersList = FXCollections.observableArrayList();

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * Initializes the friend requests table columns, custom cell value factories, and the user ComboBox formatter.
     */
    @FXML
    public void initialize() {
        reqIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        reqFromColumn.setCellValueFactory(cellData -> {
            Long senderId = cellData.getValue().getFrom();
            try {
                User sender = userService.getUser(senderId);
                return new SimpleStringProperty(sender.getFirstName() + " " + sender.getLastName() + " (ID: " + senderId + ")");
            } catch (Exception e) {
                return new SimpleStringProperty("User #" + senderId);
            }
        });
        reqStatusColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getStatus().name()));
        reqDateColumn.setCellValueFactory(cellData ->
                new SimpleStringProperty(cellData.getValue().getDate().format(DATE_FORMATTER)));
        requestsTable.setItems(requestsModel);

        sendRequestComboBox.setItems(allUsersList);
        sendRequestComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(User user) {
                return user == null ? "" : user.getFirstName() + " " + user.getLastName() + " (ID: " + user.getId() + ")";
            }

            @Override
            public User fromString(String string) {
                return null;
            }
        });
    }

    /**
     * Injects required services for loading user details and managing friend requests.
     *
     * @param userService          the UserService instance
     * @param friendRequestService the FriendRequestService instance
     */
    public void setServices(UserService userService, FriendRequestService friendRequestService) {
        this.userService = userService;
        this.friendRequestService = friendRequestService;
        refreshUsersList();
    }

    /**
     * Sets the active user whose received friend requests are displayed.
     *
     * @param user the active User, or null if none is selected
     */
    public void setActiveUser(User user) {
        this.activeUser = user;
        refresh();
    }

    /**
     * Reloads both the candidate users ComboBox and the received requests table.
     */
    public void refresh() {
        refreshUsersList();
        if (activeUser == null) {
            requestsModel.clear();
            return;
        }
        try {
            List<FriendRequest> received = friendRequestService.getReceivedRequests(activeUser.getId());
            requestsModel.setAll(received);
        } catch (ServiceException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(requestsTable, "Load Requests Error", e.getMessage());
        }
    }

    /**
     * Fetches all users from UserService and updates the ComboBox items list.
     */
    private void refreshUsersList() {
        if (userService == null) return;
        List<User> all = new ArrayList<>();
        userService.getAllUsers().forEach(all::add);
        allUsersList.setAll(all);
    }

    /**
     * Sends a new friend request from the active user to the user selected in the ComboBox.
     */
    @FXML
    private void handleSendRequest() {
        if (activeUser == null) return;
        User target = sendRequestComboBox.getValue();
        if (target == null) {
            MessageAlert.error(sendRequestComboBox, "No User Selected", "Please select a user to send a friend request to!");
            return;
        }
        try {
            friendRequestService.sendRequest(activeUser.getId(), target.getId());
            MessageAlert.info(sendRequestComboBox, "Request Sent",
                    "Friend request sent to " + target.getFirstName() + " " + target.getLastName() + "!");
        } catch (ServiceException | ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(sendRequestComboBox, "Send Request Failed", e.getMessage());
        }
    }

    /**
     * Approves the currently selected friend request.
     */
    @FXML
    private void handleAcceptRequest() {
        respondToSelectedRequest(true);
    }

    /**
     * Rejects the currently selected friend request.
     */
    @FXML
    private void handleRejectRequest() {
        respondToSelectedRequest(false);
    }

    private void respondToSelectedRequest(boolean accept) {
        if (activeUser == null) return;
        FriendRequest selectedRequest = requestsTable.getSelectionModel().getSelectedItem();
        if (selectedRequest == null) {
            MessageAlert.error(requestsTable, "No Request Selected", "Please select a friend request from the table!");
            return;
        }
        try {
            friendRequestService.respondToRequest(selectedRequest.getId(), activeUser.getId(), accept);
            MessageAlert.info(requestsTable, accept ? "Request Approved" : "Request Rejected",
                    accept ? "Friend request accepted and friendship created!" : "Friend request rejected.");
        } catch (ServiceException | ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(requestsTable, "Action Failed", e.getMessage());
        }
    }
}