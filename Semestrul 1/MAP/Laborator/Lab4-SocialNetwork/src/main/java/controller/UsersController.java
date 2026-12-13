package controller;

import domain.User;
import factory.RepositoryFactory;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Modality;
import javafx.stage.Stage;
import service.UserService;
import util.paging.Page;
import validator.RepositoryException;
import validator.ServiceException;
import validator.ValidationException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Controller responsible for the paginated users table and user CRUD operations.
 */
public class UsersController {

    @FXML
    private TableView<User> usersTable;
    @FXML
    private TableColumn<User, Long> userIdColumn;
    @FXML
    private TableColumn<User, String> firstNameColumn;
    @FXML
    private TableColumn<User, String> lastNameColumn;
    @FXML
    private TableColumn<User, Integer> ageColumn;
    @FXML
    private Button prevUsersBtn;
    @FXML
    private Label usersPageLabel;
    @FXML
    private Button nextUsersBtn;

    private UserService userService;
    private Consumer<User> onUserSelected;

    private final ObservableList<User> usersModel = FXCollections.observableArrayList();
    private int currentPage = 0;
    private final int pageSize = RepositoryFactory.getInstance().getPageSize();
    private boolean isRefreshing = false;

    /**
     * Initializes the users table columns, binds the observable list, and registers a selection listener.
     */
    @FXML
    public void initialize() {
        userIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        firstNameColumn.setCellValueFactory(new PropertyValueFactory<>("firstName"));
        lastNameColumn.setCellValueFactory(new PropertyValueFactory<>("lastName"));
        ageColumn.setCellValueFactory(new PropertyValueFactory<>("age"));
        usersTable.setItems(usersModel);

        usersTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (!isRefreshing && newSelection != null && onUserSelected != null) {
                onUserSelected.accept(newSelection);
            }
        });
    }

    /**
     * Injects the UserService and a callback triggered when a user row is selected.
     *
     * @param userService the UserService instance
     * @param onUserSelected callback receiving the newly selected User
     */
    public void setService(UserService userService, Consumer<User> onUserSelected) {
        this.userService = userService;
        this.onUserSelected = onUserSelected;
        refresh(null);
    }

    /**
     * Reloads the current page of users and restores selection if the active user is on this page.
     *
     * @param activeUser the currently active user to keep highlighted, or null if none
     */
    public void refresh(User activeUser) {
        isRefreshing = true;
        try {
            Page<User> page = userService.getUsersOnPage(currentPage, pageSize);
            List<User> usersOnPage = new ArrayList<>();
            page.getElementsOnPage().forEach(usersOnPage::add);

            if (currentPage > 0 && usersOnPage.isEmpty()) {
                currentPage--;
                refresh(activeUser);
                return;
            }

            usersModel.setAll(usersOnPage);

            int totalElements = page.getTotalNumberOfElements();
            int totalPages = Math.max(1, (int) Math.ceil((double) totalElements / pageSize));

            usersPageLabel.setText("Page " + (currentPage + 1) + " of " + totalPages + " (Total: " + totalElements + ")");
            prevUsersBtn.setDisable(currentPage == 0);
            nextUsersBtn.setDisable(currentPage + 1 >= totalPages);

            if (activeUser != null) {
                usersModel.stream()
                        .filter(u -> u.getId().equals(activeUser.getId()))
                        .findFirst()
                        .ifPresent(u -> usersTable.getSelectionModel().select(u));
            }
        } catch (ServiceException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(usersTable, "Load Error", e.getMessage());
        } finally {
            isRefreshing = false;
        }
    }

    /**
     * Navigates to the previous page of users if available.
     */
    @FXML
    private void handlePrevUsersPage() {
        if (currentPage > 0) {
            currentPage--;
            refresh(usersTable.getSelectionModel().getSelectedItem());
        }
    }

    /**
     * Navigates to the next page of users.
     */
    @FXML
    private void handleNextUsersPage() {
        currentPage++;
        refresh(usersTable.getSelectionModel().getSelectedItem());
    }

    /**
     * Opens the modal dialog in creation mode to add a new user.
     */
    @FXML
    private void handleAddUser() {
        openUserEditDialog(null);
    }

    /**
     * Opens the modal dialog in edit mode for the currently selected user.
     */
    @FXML
    private void handleUpdateUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.error(usersTable, "No User Selected", "Please select a user from the table to update!");
            return;
        }
        openUserEditDialog(selected);
    }

    /**
     * Prompts for confirmation and deletes the currently selected user.
     */
    @FXML
    private void handleDeleteUser() {
        User selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            MessageAlert.error(usersTable, "No User Selected", "Please select a user from the table to delete!");
            return;
        }

        boolean confirmed = MessageAlert.confirm(
                usersTable,
                "Confirm Deletion",
                "Are you sure you want to delete user " + selected.getFirstName() + " " + selected.getLastName() + " (ID: " + selected.getId() + ")?"
        );

        if (confirmed) {
            try {
                userService.removeUser(selected.getId());
                MessageAlert.info(usersTable, "User Deleted", "User was successfully removed.");
            } catch (ServiceException | ValidationException | RepositoryException | IllegalArgumentException e) {
                MessageAlert.error(usersTable, "Delete Failed", e.getMessage());
            }
        }
    }

    /**
     * Loads and displays the modal dialog for adding or updating a user.
     *
     * @param userToEdit the User entity to edit, or null when creating a new user
     */
    private void openUserEditDialog(User userToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/user-edit-view.fxml"));
            Scene scene = new Scene(loader.load());

            Stage dialogStage = new Stage();
            dialogStage.setTitle(userToEdit == null ? "Add User" : "Update User");
            dialogStage.initModality(Modality.WINDOW_MODAL);
            dialogStage.initOwner(usersTable.getScene().getWindow());
            dialogStage.setResizable(false);
            dialogStage.setScene(scene);

            UserEditController controller = loader.getController();
            controller.setService(userService, dialogStage, userToEdit);

            dialogStage.showAndWait();
        } catch (IOException e) {
            MessageAlert.error(usersTable, "UI Error", "Could not open user form: " + e.getMessage());
        }
    }
}