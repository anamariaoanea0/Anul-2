package domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Represents a chat message sent from one user to one or more recipients, optionally replying to another message.
 */
public class Message extends Entity<Long> {
    private final User from;
    private final List<User> to;
    private final String text;
    private final LocalDateTime date;
    private final Message reply;

    /**
     * Constructs a new Message with all fields specified.
     *
     * @param id    the unique identifier of the message
     * @param from  the sender User
     * @param to    the list of recipient Users
     * @param text  the message content
     * @param date  the timestamp when the message was sent
     * @param reply the message being replied to, or null if this is a new message
     */
    public Message(Long id, User from, List<User> to, String text, LocalDateTime date, Message reply) {
        super.setId(id);
        this.from = from;
        this.to = to;
        this.text = text;
        this.date = date;
        this.reply = reply;
    }

    /**
     * Constructs a new Message without an assigned ID, using the current timestamp.
     *
     * @param from  the sender User
     * @param to    the list of recipient Users
     * @param text  the message content
     * @param reply the message being replied to, or null if this is a new message
     */
    public Message(User from, List<User> to, String text, Message reply) {
        this(null, from, to, text, LocalDateTime.now(), reply);
    }

    /**
     * Retrieves the sender of the message.
     *
     * @return the sender User
     */
    public User getFrom() {
        return from;
    }

    /**
     * Retrieves the list of recipients of the message.
     *
     * @return the list of recipient Users
     */
    public List<User> getTo() {
        return to;
    }

    /**
     * Retrieves the text content of the message.
     *
     * @return the message text
     */
    public String getText() {
        return text;
    }

    /**
     * Retrieves the date and time when the message was sent.
     *
     * @return the timestamp of the message
     */
    public LocalDateTime getDate() {
        return date;
    }

    /**
     * Retrieves the message to which this message replies.
     *
     * @return the replied-to Message, or null if this is not a reply
     */
    public Message getReply() {
        return reply;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Message message)) return false;
        if (!super.equals(o)) return false;
        return Objects.equals(from, message.from) &&
                Objects.equals(text, message.text) &&
                Objects.equals(date, message.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), from, text, date);
    }

    @Override
    public String toString() {
        return "Message{id=" + getId() + ", from=" + from.getFirstName() + ", text='" + text + "', date=" + date + "}";
    }
}