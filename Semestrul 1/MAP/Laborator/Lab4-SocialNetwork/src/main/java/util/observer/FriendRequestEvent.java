package util.observer;

import domain.FriendRequest;

/**
 * Typed event triggered whenever a friend request is sent, approved, or rejected.
 */
public class FriendRequestEvent implements Event {

    /**
     * The type of action performed on the friend request.
     */
    public enum Type {
        SENT, APPROVED, REJECTED
    }

    private final Type type;
    private final FriendRequest friendRequest;

    /**
     * Constructs a new FriendRequestEvent.
     *
     * @param type the type of friend request event
     * @param friendRequest the FriendRequest entity involved
     */
    public FriendRequestEvent(Type type, FriendRequest friendRequest) {
        this.type = type;
        this.friendRequest = friendRequest;
    }

    /**
     * Retrieves the type of this event.
     *
     * @return the event Type
     */
    public Type getType() {
        return type;
    }

    /**
     * Retrieves the friend request associated with this event.
     *
     * @return the FriendRequest entity
     */
    public FriendRequest getFriendRequest() {
        return friendRequest;
    }
}