package util.observer;

import domain.Message;

/**
 * Typed event triggered whenever a new chat message is sent.
 */
public class MessageEvent implements Event {
    private final Message message;

    /**
     * Constructs a new MessageEvent.
     *
     * @param message the newly sent Message entity
     */
    public MessageEvent(Message message) {
        this.message = message;
    }

    /**
     * Retrieves the message associated with this event.
     *
     * @return the Message entity
     */
    public Message getMessage() {
        return message;
    }
}