package controller;

import domain.User;
import factory.RepositoryFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import service.FriendshipService;
import util.paging.Page;
import validator.RepositoryException;
import validator.ServiceException;
import validator.ValidationException;

import java.util.ArrayList;
import java.util.List;

/**
 * Controller responsible for the paginated friends list and friendship removal for the active user.
 */
public class FriendsController {

    @FXML
    private TableView<User> friendsTable;
    @FXML
    private TableColumn<User, Long> friendIdColumn;
    @FXML
    private TableColumn<User, String> friendFirstNameColumn;
    @FXML
    private TableColumn<User, String> friendLastNameColumn;
    @FXML
    private TableColumn<User, Integer> friendAgeColumn;
    @FXML
    private Button prevFriendsBtn;
    @FXML
    private Label friendsPageLabel;
    @FXML
    private Button nextFriendsBtn;

    private FriendshipService friendshipService;
    private User activeUser;

    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private int currentPage = 0;
    private final int pageSize = RepositoryFactory.getInstance().getPageSize();

    /**
     * Initializes the friends table columns and binds the observable list to the table view.
     */
    @FXML
    public void initialize() {
        friendIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        friendFirstNameColumn.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        friendLastNameColumn.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        friendAgeColumn.setCellValueFactory(new PropertyValueFactory<>("age"));
        friendsTable.setItems(friendsModel);
    }

    /**
     * Injects the FriendshipService dependency.
     *
     * @param friendshipService the FriendshipService instance
     */
    public void setService(FriendshipService friendshipService) {
        this.friendshipService = friendshipService;
    }

    /**
     * Sets the user whose friends are displayed and reloads the friends table.
     *
     * @param user the active User, or null if none is selected
     */
    public void setActiveUser(User user) {
        boolean userChanged = (this.activeUser == null && user != null)
                || (this.activeUser != null && (user == null || !this.activeUser.getId().equals(user.getId())));
        this.activeUser = user;
        if (userChanged) {
            currentPage = 0;
        }
        refresh();
    }

    /**
     * Reloads the current page of friends for the active user.
     */
    public void refresh() {
        if (activeUser == null) {
            friendsModel.clear();
            friendsPageLabel.setText("Page 1 of 1 (Total: 0)");
            prevFriendsBtn.setDisable(true);
            nextFriendsBtn.setDisable(true);
            return;
        }

        try {
            Page<User> page = friendshipService.getFriendsOnPage(activeUser.getId(), currentPage, pageSize);
            List<User> friendsOnPage = new ArrayList<>();
            page.getElementsOnPage().forEach(friendsOnPage::add);

            if (currentPage > 0 && friendsOnPage.isEmpty()) {
                currentPage--;
                refresh();
                return;
            }

            friendsModel.setAll(friendsOnPage);

            int totalElements = page.getTotalNumberOfElements();
            int totalPages = Math.max(1, (int) Math.ceil((double) totalElements / pageSize));

            friendsPageLabel.setText("Page " + (currentPage + 1) + " of " + totalPages + " (Total: " + totalElements + ")");
            prevFriendsBtn.setDisable(currentPage == 0);
            nextFriendsBtn.setDisable(currentPage + 1 >= totalPages);
        } catch (ServiceException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(friendsTable, "Load Friends Error", e.getMessage());
        }
    }

    /**
     * Navigates to the previous page of friends if available.
     */
    @FXML
    private void handlePrevFriendsPage() {
        if (currentPage > 0) {
            currentPage--;
            refresh();
        }
    }

    /**
     * Navigates to the next page of friends.
     */
    @FXML
    private void handleNextFriendsPage() {
        currentPage++;
        refresh();
    }

    /**
     * Prompts for confirmation and removes the friendship between the active user and the selected friend.
     */
    @FXML
    private void handleRemoveFriend() {
        if (activeUser == null) return;
        User selectedFriend = friendsTable.getSelectionModel().getSelectedItem();
        if (selectedFriend == null) {
            MessageAlert.error(friendsTable, "No Friend Selected", "Please select a friend from the table to remove!");
            return;
        }

        boolean confirmed = MessageAlert.confirm(
                friendsTable,
                "Remove Friend",
                "Remove " + selectedFriend.getFirstName() + " " + selectedFriend.getLastName() + " from " + activeUser.getFirstName() + "'s friends?"
        );

        if (confirmed) {
            try {
                friendshipService.removeFriendship(activeUser.getId(), selectedFriend.getId());
                MessageAlert.info(friendsTable, "Friend Removed", "Friendship was successfully removed.");
            } catch (ServiceException | ValidationException | RepositoryException | IllegalArgumentException e) {
                MessageAlert.error(friendsTable, "Remove Friend Failed", e.getMessage());
            }
        }
    }
}