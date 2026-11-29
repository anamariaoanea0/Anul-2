package domain;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Represents a friend request sent from one user to another.
 */
public class FriendRequest extends Entity<Long> {
    private final Long from;
    private final Long to;
    private FriendRequestStatus status;
    private final LocalDateTime date;

    /**
     * Constructs a new FriendRequest with all fields specified.
     *
     * @param id the unique identifier of the friend request
     * @param from the ID of the user who sent the request
     * @param to the ID of the user who receives the request
     * @param status the current status of the request
     * @param date the timestamp when the request was created
     */
    public FriendRequest(Long id, Long from, Long to, FriendRequestStatus status, LocalDateTime date) {
        super.setId(id);
        this.from = from;
        this.to = to;
        this.status = status;
        this.date = date;
    }

    /**
     * Constructs a new PENDING friend request with the current timestamp.
     *
     * @param from the ID of the user who sent the request
     * @param to the ID of the user who receives the request
     */
    public FriendRequest(Long from, Long to) {
        this(null, from, to, FriendRequestStatus.PENDING, LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES));
    }

    /**
     * Returns the ID of the sender.
     *
     * @return the sender's user ID
     */
    public Long getFrom() {
        return from;
    }

    /**
     * Returns the ID of the recipient.
     *
     * @return the recipient's user ID
     */
    public Long getTo() {
        return to;
    }

    /**
     * Returns the current status of the friend request.
     *
     * @return the status
     */
    public FriendRequestStatus getStatus() {
        return status;
    }

    /**
     * Updates the status of the friend request.
     *
     * @param status the new status
     */
    public void setStatus(FriendRequestStatus status) {
        this.status = status;
    }

    /**
     * Returns the creation date and time of the friend request.
     *
     * @return the timestamp
     */
    public LocalDateTime getDate() {
        return date;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FriendRequest that)) return false;
        if (!super.equals(o)) return false;
        return Objects.equals(from, that.from) &&
                Objects.equals(to, that.to) &&
                status == that.status &&
                Objects.equals(date, that.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), from, to, status, date);
    }

    @Override
    public String toString() {
        return "FriendRequest: id=" + getId() + ", from=" + from + ", to=" + to +
                ", status=" + status + ", date=" + date;
    }
}
