package dto;

import java.time.LocalDateTime;

/**
 * R1: Represents a chronological network activity event (friendship or friend request) for a user.
 *
 * @param date the timestamp when the event occurred
 * @param type the type of activity ("Friendship", "Sent Request", or "Received Request")
 * @param otherUser full name and id of the other user involved
 * @param status the status ("ACTIVE" for friendships, or PENDING/APPROVED/REJECTED for requests)
 */
public record HistoryEvent(LocalDateTime date, String type, String otherUser, String status) {
}