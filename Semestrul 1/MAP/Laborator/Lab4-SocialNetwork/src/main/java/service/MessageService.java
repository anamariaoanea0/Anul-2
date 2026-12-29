package service;

import domain.Friendship;
import domain.Message;
import domain.Tuple;
import domain.User;
import repository.MessageDbRepository;
import repository.Repository;
import validator.ServiceException;

import java.util.ArrayList;
import java.util.List;

import util.observer.MessageEvent;
import util.observer.Observable;
import util.observer.Observer;
import java.util.concurrent.CopyOnWriteArrayList;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * Service class for managing chat messages and enforcing messaging business rules.
 */
public class MessageService implements Observable<MessageEvent> {
    private final Repository<Long, User> userRepo;
    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepo;
    private final Repository<Long, Message> messageRepo;
    private final List<Observer<MessageEvent>> observers = new CopyOnWriteArrayList<>();
    private final ExecutorService executor;

    /**
     * Constructs a new MessageService.
     *
     * @param userRepo repository for users
     * @param friendshipRepo repository for friendships
     * @param messageRepo repository for messages
     * @param executor the shared ExecutorService used for asynchronous message sending
     */
    public MessageService(Repository<Long, User> userRepo, Repository<Tuple<Long, Long>, Friendship> friendshipRepo, Repository<Long, Message> messageRepo, ExecutorService executor) {
        this.userRepo = userRepo;
        this.friendshipRepo = friendshipRepo;
        this.messageRepo = messageRepo;
        this.executor = executor;
    }

    /**
     * Validates business rules and sends a message from one user to one or more friends,
     * optionally replying to a previously received message.
     *
     * @param fromId the ID of the sender
     * @param toIds the list of recipient user IDs
     * @param text the message content (must be non-empty)
     * @param replyToId the ID of the message being replied to, or null for a new message
     * @return the saved Message entity
     * @throws ServiceException if any business rule is violated
     */
    public Message sendMessage(Long fromId, List<Long> toIds, String text, Long replyToId) {
        if (fromId == null) {
            throw new ServiceException("Sender ID cannot be null!");
        }
        if (text == null || text.trim().isEmpty()) {
            throw new ServiceException("Message text cannot be empty!");
        }
        if (toIds == null || toIds.isEmpty()) {
            throw new ServiceException("You must select at least one recipient!");
        }

        User sender = userRepo.findOne(fromId)
                .orElseThrow(() -> new ServiceException("Sender user does not exist!"));

        List<User> recipients = new ArrayList<>();
        for (Long toId : toIds) {
            if (fromId.equals(toId)) {
                throw new ServiceException("You cannot send a message to yourself!");
            }
            User recipient = userRepo.findOne(toId)
                    .orElseThrow(() -> new ServiceException("Recipient user with ID " + toId + " does not exist!"));

            Tuple<Long, Long> friendshipId = new Tuple<>(Math.min(fromId, toId), Math.max(fromId, toId));
            if (friendshipRepo.findOne(friendshipId).isEmpty()) {
                throw new ServiceException("You can only send messages to friends! (" +
                        recipient.getFirstName() + " " + recipient.getLastName() + " is not your friend)");
            }
            recipients.add(recipient);
        }

        Message replyMessage = null;
        if (replyToId != null) {
            replyMessage = messageRepo.findOne(replyToId)
                    .orElseThrow(() -> new ServiceException("The message you are replying to does not exist!"));

            boolean wasReceivedBySender = replyMessage.getTo().stream()
                    .anyMatch(u -> u.getId().equals(fromId));
            if (!wasReceivedBySender) {
                throw new ServiceException("You can only reply to a message that you received!");
            }
        }

        Message message = new Message(sender, recipients, text.trim(), replyMessage);
        messageRepo.save(message);

        notifyObservers(new MessageEvent(message));

        return message;
    }

    /**
     * Retrieves the chronological conversation between two users.
     *
     * @param user1Id the ID of the first user
     * @param user2Id the ID of the second user
     * @return a list of Message entities ordered chronologically
     * @throws ServiceException if the repository does not support conversation queries
     */
    public List<Message> getConversation(Long user1Id, Long user2Id) {
        if (messageRepo instanceof MessageDbRepository dbRepo) {
            return dbRepo.findConversation(user1Id, user2Id);
        }
        throw new ServiceException("Conversation loading is only supported for DATABASE repository!");
    }

    /**
     * Registers a new observer to receive message notifications.
     *
     * @param observer the observer to add
     */
    @Override
    public void addObserver(Observer<MessageEvent> observer) {
        observers.add(observer);
    }

    /**
     * Unregisters an existing observer so it no longer receives message notifications.
     *
     * @param observer the observer to remove
     */
    @Override
    public void removeObserver(Observer<MessageEvent> observer) {
        observers.remove(observer);
    }

    /**
     * Notifies all registered observers about a new message event.
     *
     * @param event the MessageEvent describing the new message
     */
    @Override
    public void notifyObservers(MessageEvent event) {
        observers.forEach(observer -> observer.update(event));
    }

    /**
     * Asynchronously sends a message after a simulated 3-second delay,
     * without blocking the JavaFX Application Thread.
     *
     * @param fromId the ID of the sender
     * @param toIds the list of recipient user IDs
     * @param text the message content
     * @param replyToId the ID of the message being replied to, or null
     * @return a CompletableFuture that completes with the saved Message entity
     */
    public CompletableFuture<Message> sendMessageAsync(Long fromId, List<Long> toIds, String text, Long replyToId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServiceException("Message sending was interrupted!");
            }
            return sendMessage(fromId, toIds, text, replyToId);
        }, executor);
    }

}