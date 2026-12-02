package repository;

import domain.FriendRequest;
import domain.FriendRequestStatus;
import validator.RepositoryException;
import validator.Validator;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL database repository implementation for managing FriendRequest entities.
 */
public class FriendRequestDbRepository implements Repository<Long, FriendRequest> {
    private final Validator<FriendRequest> validator;
    private final String url;
    private final String user;
    private final String password;

    /**
     * Constructs a new FriendRequestDbRepository with the required database connection details.
     *
     * @param validator the Validator used to validate FriendRequest entities
     * @param url the JDBC URL used to connect to the database
     * @param user the database username
     * @param password the database password
     */
    public FriendRequestDbRepository(Validator<FriendRequest> validator, String url, String user, String password) {
        this.validator = validator;
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Extracts a FriendRequest entity from the current row of a ResultSet.
     *
     * @param resultSet the ResultSet positioned at a valid row
     * @return the constructed FriendRequest entity
     * @throws SQLException if a database access error occurs while reading columns
     */
    private FriendRequest extractEntity(ResultSet resultSet) throws SQLException {
        Long id = resultSet.getLong("id");
        Long fromId = resultSet.getLong("from_id");
        Long toId = resultSet.getLong("to_id");
        FriendRequestStatus status = FriendRequestStatus.valueOf(resultSet.getString("status"));
        LocalDateTime date = resultSet.getTimestamp("date").toLocalDateTime();
        return new FriendRequest(id, fromId, toId, status, date);
    }

    /**
     * Finds a friend request by its unique identifier.
     *
     * @param id the ID of the friend request to find
     * @return an Optional containing the found FriendRequest, or Optional.empty() if not found
     * @throws IllegalArgumentException if id is null
     * @throws RepositoryException if a database error occurs during the query
     */
    @Override
    public Optional<FriendRequest> findOne(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("The ID cannot be null!");
        }

        String sql = "SELECT * FROM friend_requests WHERE id = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(extractEntity(resultSet));
                }
            }
        } catch (SQLException e) {
            throw new RepositoryException("Database error when searching for friend request with ID: " + id, e);
        }

        return Optional.empty();
    }

    /**
     * Retrieves all friend requests from the database, ordered by ID.
     *
     * @return an Iterable containing all stored FriendRequest entities
     * @throws RepositoryException if a database error occurs while retrieving the records
     */
    @Override
    public Iterable<FriendRequest> findAll() {
        List<FriendRequest> requests = new ArrayList<>();
        String sql = "SELECT * FROM friend_requests ORDER BY id";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                requests.add(extractEntity(resultSet));
            }
        } catch (SQLException e) {
            throw new RepositoryException("Error retrieving all friend requests from the database", e);
        }

        return requests;
    }

    /**
     * Validates and persists a new friend request into the database, assigning its generated ID.
     *
     * @param entity the FriendRequest entity to save
     * @return Optional.empty() if the entity was successfully saved, or an Optional containing the entity if it already exists
     * @throws IllegalArgumentException if entity is null
     * @throws RepositoryException if a database error occurs during insertion
     */
    @Override
    public Optional<FriendRequest> save(FriendRequest entity) {
        if (entity == null) {
            throw new IllegalArgumentException("The friend request cannot be null!");
        }
        validator.validate(entity);

        if (entity.getId() != null && findOne(entity.getId()).isPresent()) {
            return Optional.of(entity);
        }

        String sql = "INSERT INTO friend_requests (from_id, to_id, status, date) VALUES (?, ?, ?, ?) RETURNING id";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, entity.getFrom());
            statement.setLong(2, entity.getTo());
            statement.setString(3, entity.getStatus().name());
            statement.setTimestamp(4, Timestamp.valueOf(entity.getDate()));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    entity.setId(resultSet.getLong("id"));
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new RepositoryException("Error saving the friend request to the database", e);
        }

        return Optional.of(entity);
    }

    /**
     * Validates and updates the status of an existing friend request in the database.
     *
     * @param entity the FriendRequest entity with updated fields
     * @return Optional.empty() if the update succeeded, or an Optional containing the entity if its ID is null or does not exist
     * @throws IllegalArgumentException if entity is null
     * @throws RepositoryException if a database error occurs during the update
     */
    @Override
    public Optional<FriendRequest> update(FriendRequest entity) {
        if (entity == null) {
            throw new IllegalArgumentException("The friend request cannot be null!");
        }
        validator.validate(entity);

        if (entity.getId() == null || findOne(entity.getId()).isEmpty()) {
            return Optional.of(entity);
        }

        String sql = "UPDATE friend_requests SET status = ? WHERE id = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, entity.getStatus().name());
            statement.setLong(2, entity.getId());

            statement.executeUpdate();
            return Optional.empty();

        } catch (SQLException e) {
            throw new RepositoryException("Error updating friend request with ID: " + entity.getId(), e);
        }
    }

    /**
     * Deletes a friend request with the specified ID from the database.
     *
     * @param id the ID of the friend request to delete
     * @return an Optional containing the deleted FriendRequest if it existed, or Optional.empty() if no matching record was found
     * @throws IllegalArgumentException if id is null
     * @throws RepositoryException if a database error occurs during deletion
     */
    @Override
    public Optional<FriendRequest> delete(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("The ID cannot be null!");
        }

        Optional<FriendRequest> requestToDelete = findOne(id);
        if (requestToDelete.isEmpty()) {
            return Optional.empty();
        }

        String sql = "DELETE FROM friend_requests WHERE id = ?";

        try (Connection connection = DriverManager.getConnection(url, user, password);
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);
            statement.executeUpdate();
            return requestToDelete;

        } catch (SQLException e) {
            throw new RepositoryException("Error deleting friend request with ID: " + id, e);
        }
    }
}