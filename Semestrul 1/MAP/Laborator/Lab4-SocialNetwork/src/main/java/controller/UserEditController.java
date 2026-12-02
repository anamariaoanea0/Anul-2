package controller;

import domain.User;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import service.UserService;
import validator.RepositoryException;
import validator.ServiceException;
import validator.ValidationException;

/**
 * Controller for the modal dialog used to add a new user or update an existing user.
 */
public class UserEditController {

    @FXML
    private Label titleLabel;

    @FXML
    private TextField firstNameField;

    @FXML
    private TextField lastNameField;

    @FXML
    private TextField ageField;

    private UserService userService;
    private Stage dialogStage;
    private User userToEdit;

    /**
     * Initializes the controller with the required service, stage reference, and optional user to edit.
     *
     * @param userService the UserService used to persist changes
     * @param dialogStage the modal Stage hosting this view
     * @param userToEdit  the User entity to edit, or null if creating a new user
     */
    public void setService(UserService userService, Stage dialogStage, User userToEdit) {
        this.userService = userService;
        this.dialogStage = dialogStage;
        this.userToEdit = userToEdit;

        if (userToEdit != null) {
            titleLabel.setText("Update User (ID: " + userToEdit.getId() + ")");
            firstNameField.setText(userToEdit.getFirstName());
            lastNameField.setText(userToEdit.getLastName());
            ageField.setText(String.valueOf(userToEdit.getAge()));
        } else {
            titleLabel.setText("Add New User");
        }
    }

    /**
     * Validates the input fields, persists the new or updated user through UserService, and closes the dialog on success.
     */
    @FXML
    private void handleSave() {
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String ageText = ageField.getText().trim();

        int age;
        try {
            age = Integer.parseInt(ageText);
        } catch (NumberFormatException e) {
            MessageAlert.error(ageField, "Invalid Age", "Age must be a valid integer number!");
            return;
        }

        try {
            if (userToEdit == null) {
                userService.addUser(firstName, lastName, age);
                MessageAlert.info(firstNameField, "User Added", "User " + firstName + " " + lastName + " was successfully added!");
            } else {
                userService.updateUser(userToEdit.getId(), firstName, lastName, age);
                MessageAlert.info(firstNameField, "User Updated", "User details were successfully updated!");
            }
            dialogStage.close();
        } catch (ServiceException | ValidationException | RepositoryException | IllegalArgumentException e) {
            MessageAlert.error(firstNameField, "Operation Failed", e.getMessage());
        }
    }

    /**
     * Closes the modal dialog without saving any changes.
     */
    @FXML
    private void handleCancel() {
        dialogStage.close();
    }
}