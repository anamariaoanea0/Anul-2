package repository;

import domain.Message;
import domain.User;
import validator.RepositoryException;
import validator.Validator;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL database repository implementation for managing Message entities.
 */
public class MessageDbRepository implements Repository<Long, Message> {
    private final Validator<Message> validator;
    private final String url;
    private final String user;
    private final String password;

    /**
     * Constructs a new MessageDbRepository with the required database connection details.
     *
     * @param validator the Validator used to validate Message entities
     * @param url the JDBC URL used to connect to the database
     * @param user the database username
     * @param password the database password
     */
    public MessageDbRepository(Validator<Message> validator, String url, String user, String password) {
        this.validator = validator;
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Finds a message by its unique identifier, including its sender and list of recipients.
     *
     * @param id the ID of the message to find, must not be null
     * @return an Optional containing the found Message, or empty if not found
     * @throws IllegalArgumentException if id is null
     * @throws RepositoryException if a database access error occurs
     */
    @Override
    public Optional<Message> findOne(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Message ID cannot be null!");
        }

        String sql = """
                SELECT messages.id, messages.text, messages.date,
                       sender.id AS sender_id,
                       sender.first_name AS sender_first_name,
                       sender.last_name AS sender_last_name,
                       sender.age AS sender_age,
                       recipient.id AS recipient_id,
                       recipient.first_name AS recipient_first_name,
                       recipient.last_name AS recipient_last_name,
                       recipient.age AS recipient_age
                FROM messages
                JOIN users sender ON messages.from_id = sender.id
                LEFT JOIN message_recipients ON messages.id = message_recipients.message_id
                LEFT JOIN users recipient ON message_recipients.to_id = recipient.id
                WHERE messages.id = ?
                """;

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                User sender = null;
                String text = null;
                LocalDateTime date = null;
                List<User> recipients = new ArrayList<>();

                while (resultSet.next()) {
                    if (sender == null) {
                        sender = new User(
                                resultSet.getLong("sender_id"),
                                resultSet.getString("sender_first_name"),
                                resultSet.getString("sender_last_name"),
                                resultSet.getInt("sender_age")
                        );
                        text = resultSet.getString("text");
                        date = resultSet.getTimestamp("date").toLocalDateTime();
                    }

                    long recipientId = resultSet.getLong("recipient_id");
                    if (!resultSet.wasNull()) {
                        recipients.add(new User(
                                recipientId,
                                resultSet.getString("recipient_first_name"),
                                resultSet.getString("recipient_last_name"),
                                resultSet.getInt("recipient_age")
                        ));
                    }
                }

                if (sender != null) {
                    return Optional.of(new Message(id, sender, recipients, text, date, null));
                }
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error when searching for message with ID: " + id, e);
        }

        return Optional.empty();
    }

    /**
     * Retrieves all messages from the database.
     *
     * @return an Iterable of all messages
     */
    @Override
    public Iterable<Message> findAll() {
        List<Message> messages = new ArrayList<>();
        String sql = "SELECT id FROM messages ORDER BY date ASC, id ASC";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                findOne(rs.getLong("id")).ifPresent(messages::add);
            }
        } catch (SQLException e) {
            throw new RepositoryException("Error retrieving all messages", e);
        }
        return messages;
    }

    /**
     * Saves a new message into the messages and message_recipients tables within a single transaction.
     *
     * @param entity the Message entity to save, must not be null
     * @return Optional.empty() if saved successfully
     * @throws IllegalArgumentException if entity is null
     * @throws RepositoryException if a database access error occurs
     */
    @Override
    public Optional<Message> save(Message entity) {
        if (entity == null) {
            throw new IllegalArgumentException("Message cannot be null!");
        }
        validator.validate(entity);

        String insertMessageSql = "INSERT INTO messages (from_id, text, date, reply_to) VALUES (?, ?, ?, ?) RETURNING id";
        String insertRecipientSql = "INSERT INTO message_recipients (message_id, to_id) VALUES (?, ?)";

        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (PreparedStatement msgStmt = connection.prepareStatement(insertMessageSql)) {
                msgStmt.setLong(1, entity.getFrom().getId());
                msgStmt.setString(2, entity.getText());
                msgStmt.setTimestamp(3, Timestamp.valueOf(entity.getDate()));
                if (entity.getReply() != null && entity.getReply().getId() != null) {
                    msgStmt.setLong(4, entity.getReply().getId());
                } else {
                    msgStmt.setNull(4, Types.BIGINT);
                }

                try (ResultSet rs = msgStmt.executeQuery()) {
                    if (rs.next()) {
                        entity.setId(rs.getLong("id"));
                    }
                }

                try (PreparedStatement recStmt = connection.prepareStatement(insertRecipientSql)) {
                    for (User recipient : entity.getTo()) {
                        recStmt.setLong(1, entity.getId());
                        recStmt.setLong(2, recipient.getId());
                        recStmt.addBatch();
                    }
                    recStmt.executeBatch();
                }

                connection.commit();
                return Optional.empty();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RepositoryException("Error saving message to the database: " + e.getMessage(), e);
        }
    }

    /**
     * Deletes a message by its ID.
     *
     * @param id the ID of the message to delete, must not be null
     * @return an Optional containing the deleted Message, or empty if not found
     */
    @Override
    public Optional<Message> delete(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Message ID cannot be null!");
        }
        Optional<Message> toDelete = findOne(id);
        if (toDelete.isEmpty()) {
            return Optional.empty();
        }

        String sql = "DELETE FROM messages WHERE id = ?";
        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
            return toDelete;
        } catch (SQLException e) {
            throw new RepositoryException("Error deleting message with ID: " + id, e);
        }
    }

    /**
     * Retrieves the chronological conversation between two users using a single SQL SELECT query.
     *
     * @param user1Id the ID of the first user
     * @param user2Id the ID of the second user
     * @return a list of Message entities ordered chronologically by date
     * @throws IllegalArgumentException if either user ID is null
     * @throws RepositoryException if a database access error occurs
     */
    public List<Message> findConversation(Long user1Id, Long user2Id) {
        if (user1Id == null || user2Id == null) {
            throw new IllegalArgumentException("User IDs cannot be null!");
        }

        List<Message> conversation = new ArrayList<>();
        String sql = """
                SELECT messages.id, messages.text, messages.date,
                       sender.id AS sender_id,
                       sender.first_name AS sender_first_name,
                       sender.last_name AS sender_last_name,
                       sender.age AS sender_age,
                       recipient.id AS recipient_id,
                       recipient.first_name AS recipient_first_name,
                       recipient.last_name AS recipient_last_name,
                       recipient.age AS recipient_age,
                       replied_message.id AS reply_id,
                       replied_message.text AS reply_text,
                       replied_message.date AS reply_date,
                       replied_sender.id AS reply_sender_id,
                       replied_sender.first_name AS reply_sender_first_name,
                       replied_sender.last_name AS reply_sender_last_name,
                       replied_sender.age AS reply_sender_age
                FROM messages
                JOIN message_recipients ON messages.id = message_recipients.message_id
                JOIN users sender ON messages.from_id = sender.id
                JOIN users recipient ON message_recipients.to_id = recipient.id
                LEFT JOIN messages replied_message ON messages.reply_to = replied_message.id
                LEFT JOIN users replied_sender ON replied_message.from_id = replied_sender.id
                WHERE (messages.from_id = ? AND message_recipients.to_id = ?)
                   OR (messages.from_id = ? AND message_recipients.to_id = ?)
                ORDER BY messages.date ASC, messages.id ASC
                """;

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, user1Id);
            statement.setLong(2, user2Id);
            statement.setLong(3, user2Id);
            statement.setLong(4, user1Id);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    User sender = new User(
                            resultSet.getLong("sender_id"),
                            resultSet.getString("sender_first_name"),
                            resultSet.getString("sender_last_name"),
                            resultSet.getInt("sender_age")
                    );
                    User recipient = new User(
                            resultSet.getLong("recipient_id"),
                            resultSet.getString("recipient_first_name"),
                            resultSet.getString("recipient_last_name"),
                            resultSet.getInt("recipient_age")
                    );

                    Message replyMessage = null;
                    long replyId = resultSet.getLong("reply_id");
                    if (!resultSet.wasNull()) {
                        User replySender = new User(
                                resultSet.getLong("reply_sender_id"),
                                resultSet.getString("reply_sender_first_name"),
                                resultSet.getString("reply_sender_last_name"),
                                resultSet.getInt("reply_sender_age")
                        );
                        replyMessage = new Message(
                                replyId,
                                replySender,
                                List.of(),
                                resultSet.getString("reply_text"),
                                resultSet.getTimestamp("reply_date").toLocalDateTime(),
                                null
                        );
                    }

                    Message message = new Message(
                            resultSet.getLong("id"),
                            sender,
                            List.of(recipient),
                            resultSet.getString("text"),
                            resultSet.getTimestamp("date").toLocalDateTime(),
                            replyMessage
                    );
                    conversation.add(message);
                }
            }
        } catch (SQLException e) {
            throw new RepositoryException("Error retrieving conversation between users " + user1Id + " and " + user2Id, e);
        }

        return conversation;
    }
}