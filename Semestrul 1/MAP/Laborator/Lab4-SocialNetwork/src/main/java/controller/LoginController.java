package controller;

import domain.User;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import service.FriendRequestService;
import service.FriendshipService;
import service.MessageService;
import service.UserService;
import validator.RepositoryException;
import validator.ServiceException;

import java.io.IOException;

/**
 * Controller for the login window. Remains open so multiple users can log in sequentially.
 */
public class LoginController {

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label errorLabel;

    private UserService userService;
    private FriendshipService friendshipService;
    private FriendRequestService friendRequestService;
    private MessageService messageService;

    /**
     * Injects application services needed for authentication and opening user windows.
     *
     * @param userService service for user authentication and queries
     * @param friendshipService service for friendship management
     * @param friendRequestService service for friend request management
     * @param messageService service for chat messaging
     */
    public void setServices(UserService userService, FriendshipService friendshipService, FriendRequestService friendRequestService, MessageService messageService) {
        this.userService = userService;
        this.friendshipService = friendshipService;
        this.friendRequestService = friendRequestService;
        this.messageService = messageService;
    }

    /**
     * Authenticates the user via UserService and opens a dedicated window on success.
     */
    @FXML
    private void handleLogin() {
        errorLabel.setText("");
        String username = usernameField.getText();
        String password = passwordField.getText();

        try {
            User authenticatedUser = userService.authenticate(username, password);
            openUserWindow(authenticatedUser);
            usernameField.clear();
            passwordField.clear();
        } catch (ServiceException | RepositoryException e) {
            errorLabel.setText(e.getMessage());
        }
    }

    /**
     * Opens a new independent Stage for the authenticated user and registers observer cleanup on close.
     *
     * @param user the authenticated User
     */
    private void openUserWindow(User user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/user-window.fxml"));
            Scene scene = new Scene(loader.load());

            var css = getClass().getResource("/style.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            UserWindowController controller = loader.getController();
            controller.init(user, userService, friendshipService, friendRequestService, messageService);

            Stage userStage = new Stage();
            userStage.setTitle(user.getFirstName() + " " + user.getLastName() + " (@" + user.getUsername() + ")");
            userStage.setScene(scene);
            userStage.setOnCloseRequest(event -> controller.cleanup());
            userStage.show();
        } catch (IOException e) {
            MessageAlert.error(usernameField, "UI Error", "Could not open user window: " + e.getMessage());
        }
    }
}