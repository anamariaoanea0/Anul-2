package validator;

import domain.FriendRequest;

/**
 * Validator implementation for the FriendRequest entity.
 */
public class FriendRequestValidator implements Validator<FriendRequest> {

    /**
     * Validates the given FriendRequest entity.
     *
     * @param entity the FriendRequest entity to be validated
     * @throws ValidationException if any required field is invalid
     */
    @Override
    public void validate(FriendRequest entity) throws ValidationException {
        if (entity == null) {
            throw new ValidationException("Friend request cannot be null!");
        }
        String errors = "";
        if (entity.getFrom() == null) {
            errors += "Sender ID cannot be null! ";
        }
        if (entity.getTo() == null) {
            errors += "Recipient ID cannot be null! ";
        }
        if (entity.getFrom() != null && entity.getFrom().equals(entity.getTo())) {
            errors += "A user cannot send a friend request to themselves! ";
        }
        if (entity.getStatus() == null) {
            errors += "Status cannot be null! ";
        }
        if (entity.getDate() == null) {
            errors += "Date cannot be null! ";
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors.trim());
        }
    }
}
