package app;

import controller.MainController;
import controller.MessageAlert;
import domain.FriendRequest;
import domain.Friendship;
import domain.Tuple;
import domain.User;
import factory.RepositoryFactory;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import repository.Repository;
import service.FriendRequestService;
import service.FriendshipService;
import service.RaportService;
import service.UserService;
import validator.FriendRequestValidator;
import validator.FriendshipValidator;
import validator.RepositoryException;
import validator.UserValidator;
import validator.ValidationException;
import validator.Validator;

/**
 * JavaFX entry point for the Social Network GUI application.
 */
public class SocialNetworkApplication extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            Validator<User> baseUserValidator = new UserValidator();
            Validator<User> strictNameValidator = user -> {
                if (user.getFirstName() != null && !user.getFirstName().isEmpty()) {
                    if (!Character.isUpperCase(user.getFirstName().charAt(0))) {
                        throw new ValidationException("First name must start with an uppercase letter!");
                    }
                }
            };

            Validator<User> userValidator = baseUserValidator.andThen(strictNameValidator);
            Validator<Friendship> friendshipValidator = new FriendshipValidator();
            Validator<FriendRequest> requestValidator = new FriendRequestValidator();

            RepositoryFactory factory = RepositoryFactory.getInstance();
            Repository<Long, User> userRepo = factory.createUserRepository(userValidator);
            Repository<Tuple<Long, Long>, Friendship> friendshipRepo = factory.createFriendshipRepository(friendshipValidator);
            Repository<Long, FriendRequest> requestRepo = factory.createFriendRequestRepository(requestValidator);

            UserService userService = new UserService(userRepo, friendshipRepo);
            FriendshipService friendshipService = new FriendshipService(userRepo, friendshipRepo);
            FriendRequestService friendRequestService = new FriendRequestService(userRepo, friendshipRepo, requestRepo, friendshipService);
            RaportService raportService = new RaportService(userRepo, friendshipRepo, requestRepo);

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/main-view.fxml"));
            Scene scene = new Scene(loader.load());

            var css = getClass().getResource("/style.css");
            if (css != null) {
                scene.getStylesheets().add(css.toExternalForm());
            }

            MainController mainController = loader.getController();
            mainController.setServices(userService, friendshipService, friendRequestService, raportService);

            primaryStage.setTitle("Social Network");
            primaryStage.setScene(scene);
            primaryStage.show();

        } catch (RepositoryException e) {
            MessageAlert.error(null, "Database / Configuration Error", e.getMessage());
        } catch (Exception e) {
            MessageAlert.error(null, "Startup Error", "Failed to launch application: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}