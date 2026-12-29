package controller;

import domain.Message;
import domain.User;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import service.FriendshipService;
import service.MessageService;
import util.observer.MessageEvent;
import util.observer.Observer;
import util.paging.Page;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for the real-time asynchronous chat tab.
 * Displays conversations using a custom ListView CellFactory and listens to typed MessageEvent updates.
 */
public class ChatController implements Observer<MessageEvent> {

    /**
     * Delivery status of a chat item displayed in the ListView.
     */
    private enum DeliveryStatus {
        SENDING, SENT, FAILED
    }

    /**
     * Wrapper around a Message to track its asynchronous delivery status in the UI.
     */
    private static class ChatItem {
        private Message message;
        private DeliveryStatus status;

        ChatItem(Message message, DeliveryStatus status) {
            this.message = message;
            this.status = status;
        }

        Message getMessage() {
            return message;
        }

        void setMessage(Message message) {
            this.message = message;
        }

        DeliveryStatus getStatus() {
            return status;
        }

        void setStatus(DeliveryStatus status) {
            this.status = status;
        }
    }

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    @FXML
    private ListView<User> friendsListView;

    @FXML
    private Label chatHeaderLabel;

    @FXML
    private ListView<ChatItem> messagesListView;

    @FXML
    private HBox replyBanner;

    @FXML
    private Label replyLabel;

    @FXML
    private TextField messageInputField;

    private User loggedUser;
    private FriendshipService friendshipService;
    private MessageService messageService;
    private User activeChatFriend;
    private Message replyingTo;

    private final ObservableList<User> friendsModel = FXCollections.observableArrayList();
    private final ObservableList<ChatItem> messagesModel = FXCollections.observableArrayList();

    /**
     * Configures the friends ListView (multi-select) and the custom CellFactory for chat messages.
     */
    @FXML
    public void initialize() {
        friendsListView.setItems(friendsModel);
        friendsListView.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        friendsListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(User item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getFirstName() + " " + item.getLastName());
            }
        });

        friendsListView.getSelectionModel().selectedItemProperty().addListener((obs, oldFriend, newFriend) -> {
            if (newFriend != null) {
                activeChatFriend = newFriend;
                handleCancelReply();
                loadConversation(newFriend);
            }
        });

        messagesListView.setItems(messagesModel);
        messagesListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ChatItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                Message msg = item.getMessage();
                VBox box = new VBox(2);

                String statusText = switch (item.getStatus()) {
                    case SENDING -> "Sending...";
                    case FAILED -> "[NOT SENT]";
                    case SENT -> msg.getDate().format(TIME_FORMATTER);
                };

                Label header = new Label(msg.getFrom().getFirstName() + " " + msg.getFrom().getLastName() + " • " + statusText);
                header.getStyleClass().add(
                        item.getStatus() == DeliveryStatus.FAILED ? "chat-header-failed" : "chat-header"
                );
                box.getChildren().add(header);

                if (msg.getReply() != null) {
                    String preview = msg.getReply().getText();
                    if (preview.length() > 40) {
                        preview = preview.substring(0, 40) + "...";
                    }
                    Label replyInfo = new Label("Re: " + msg.getReply().getFrom().getFirstName() + ": \"" + preview + "\"");
                    replyInfo.getStyleClass().add("chat-reply-info");
                    box.getChildren().add(replyInfo);
                }

                Label body = new Label(msg.getText());
                body.setWrapText(true);
                box.getChildren().add(body);

                setGraphic(box);
            }
        });
    }

    /**
     * Initializes the chat controller with the logged-in user and required services,
     * and registers it as an observer for MessageEvent.
     *
     * @param user the authenticated User
     * @param friendshipService service for retrieving friends
     * @param messageService service for sending and loading messages
     */
    public void init(User user, FriendshipService friendshipService, MessageService messageService) {
        this.loggedUser = user;
        this.friendshipService = friendshipService;
        this.messageService = messageService;

        refreshFriendsList();
        messageService.addObserver(this);
    }

    /**
     * Reloads the logged-in user's friends list.
     */
    public void refreshFriendsList() {
        if (loggedUser == null || friendshipService == null) return;
        try {
            Page<User> page = friendshipService.getFriendsOnPage(loggedUser.getId(), 0, 1000);
            List<User> friends = new ArrayList<>();
            page.getElementsOnPage().forEach(friends::add);
            friendsModel.setAll(friends);
        } catch (RuntimeException e) {
            MessageAlert.error(friendsListView, "Load Friends Error", e.getMessage());
        }
    }

    /**
     * Loads the chronological conversation between the logged-in user and the selected friend.
     *
     * @param friend the selected friend
     */
    private void loadConversation(User friend) {
        chatHeaderLabel.setText("Chat with " + friend.getFirstName() + " " + friend.getLastName());
        try {
            List<Message> history = messageService.getConversation(loggedUser.getId(), friend.getId());
            List<ChatItem> items = history.stream()
                    .map(m -> new ChatItem(m, DeliveryStatus.SENT))
                    .collect(Collectors.toList());
            messagesModel.setAll(items);
            if (!messagesModel.isEmpty()) {
                messagesListView.scrollTo(messagesModel.size() - 1);
            }
        } catch (RuntimeException e) {
            MessageAlert.error(messagesListView, "Load Chat Error", e.getMessage());
        }
    }

    /**
     * Marks the currently selected received message as the target for a reply.
     */
    @FXML
    private void handleReplySelected() {
        ChatItem selected = messagesListView.getSelectionModel().getSelectedItem();
        if (selected == null || selected.getMessage().getId() == null) {
            MessageAlert.error(messagesListView, "No Message Selected", "Please select a delivered message to reply to!");
            return;
        }
        if (selected.getMessage().getFrom().getId().equals(loggedUser.getId())) {
            MessageAlert.error(messagesListView, "Invalid Reply", "You can only reply to a message received from someone else!");
            return;
        }
        replyingTo = selected.getMessage();
        replyLabel.setText("Replying to " + replyingTo.getFrom().getFirstName() + ": \"" + replyingTo.getText() + "\"");
        replyBanner.setVisible(true);
        replyBanner.setManaged(true);
    }

    /**
     * Cancels the active reply mode.
     */
    @FXML
    private void handleCancelReply() {
        replyingTo = null;
        replyBanner.setVisible(false);
        replyBanner.setManaged(false);
    }

    /**
     * Sends a message asynchronously to one or more selected friends.
     * Immediately displays the message with "Sending...", then updates to the timestamp on success
     * or marks it as "[NOT SENT]" and shows an alert on error.
     */
    @FXML
    private void handleSendMessage() {
        List<User> selectedFriends = new ArrayList<>(friendsListView.getSelectionModel().getSelectedItems());
        if (selectedFriends.isEmpty()) {
            MessageAlert.error(messageInputField, "No Recipient", "Please select at least one friend!");
            return;
        }

        String text = messageInputField.getText();
        if (text == null || text.trim().isEmpty()) {
            MessageAlert.error(messageInputField, "Empty Message", "Message text cannot be empty!");
            return;
        }

        List<Long> recipientIds = selectedFriends.stream().map(User::getId).collect(Collectors.toList());
        Long replyToId = (replyingTo != null) ? replyingTo.getId() : null;
        Message replySnapshot = replyingTo;

        Message pendingMessage = new Message(loggedUser, selectedFriends, text.trim(), replySnapshot);
        ChatItem pendingItem = new ChatItem(pendingMessage, DeliveryStatus.SENDING);

        if (activeChatFriend != null && recipientIds.contains(activeChatFriend.getId())) {
            messagesModel.add(pendingItem);
            messagesListView.scrollTo(messagesModel.size() - 1);
        }

        messageInputField.clear();
        handleCancelReply();

        messageService.sendMessageAsync(loggedUser.getId(), recipientIds, text.trim(), replyToId)
                .thenAccept(savedMessage -> Platform.runLater(() -> {
                    pendingItem.setMessage(savedMessage);
                    pendingItem.setStatus(DeliveryStatus.SENT);
                    messagesListView.refresh();
                }))
                .exceptionally(ex -> {
                    Platform.runLater(() -> {
                        pendingItem.setStatus(DeliveryStatus.FAILED);
                        messagesListView.refresh();
                        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                        MessageAlert.error(messagesListView, "Send Failed", cause.getMessage());
                    });
                    return null;
                });
    }

    /**
     * Handles real-time MessageEvent notifications.
     * Adds incoming messages directly to the ObservableList without reloading the conversation.
     *
     * @param event the MessageEvent containing the newly sent message
     */
    @Override
    public void update(MessageEvent event) {
        Message msg = event.getMessage();
        Long myId = loggedUser.getId();

        if (msg.getFrom().getId().equals(myId)) {
            return;
        }

        boolean isRecipient = msg.getTo().stream().anyMatch(u -> u.getId().equals(myId));
        if (!isRecipient) {
            return;
        }

        Platform.runLater(() -> {
            if (activeChatFriend != null && msg.getFrom().getId().equals(activeChatFriend.getId())) {
                messagesModel.add(new ChatItem(msg, DeliveryStatus.SENT));
                messagesListView.scrollTo(messagesModel.size() - 1);
            }
        });
    }

    /**
     * Unregisters this controller from MessageService when the user window closes.
     */
    public void cleanup() {
        if (messageService != null) {
            messageService.removeObserver(this);
        }
    }
}