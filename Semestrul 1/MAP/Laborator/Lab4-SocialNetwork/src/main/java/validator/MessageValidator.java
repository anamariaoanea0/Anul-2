package validator;

import domain.Message;

/**
 * Validator implementation for the Message entity.
 */
public class MessageValidator implements Validator<Message> {

    /**
     * Validates the given Message entity.
     *
     * @param entity the Message entity to validate
     * @throws ValidationException if any required field is null or empty
     */
    @Override
    public void validate(Message entity) throws ValidationException {
        if (entity == null) {
            throw new ValidationException("Message cannot be null!");
        }
        String errors = "";
        if (entity.getFrom() == null || entity.getFrom().getId() == null) {
            errors += "Sender cannot be null! ";
        }
        if (entity.getTo() == null || entity.getTo().isEmpty()) {
            errors += "Message must have at least one recipient! ";
        }
        if (entity.getText() == null || entity.getText().trim().isEmpty()) {
            errors += "Message text cannot be empty! ";
        }
        if (entity.getDate() == null) {
            errors += "Message date cannot be null! ";
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors.trim());
        }
    }
}