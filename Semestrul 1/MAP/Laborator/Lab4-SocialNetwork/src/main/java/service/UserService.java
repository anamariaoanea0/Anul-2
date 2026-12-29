package service;

import domain.Friendship;
import domain.Tuple;
import domain.User;
import repository.PagingRepository;
import repository.Repository;
import repository.UserDbRepository;
import util.observer.NetworkChangeEvent;
import util.observer.Observable;
import util.observer.Observer;
import util.paging.Page;
import util.paging.Pageable;
import validator.ServiceException;
import validator.ValidationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Service class for managing the social network logic for User entity.
 */
public class UserService implements Observable<NetworkChangeEvent> {
    private final Repository<Long, User> userRepo;
    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepo;
    private final List<Observer<NetworkChangeEvent>> observers = new ArrayList<>();

    public UserService(Repository<Long, User> userRepo, Repository<Tuple<Long, Long>, Friendship> friendshipRepo) {
        this.userRepo = userRepo;
        this.friendshipRepo = friendshipRepo;
    }

    /**
     * Adds a new user to the network.
     * Generates a new ID automatically based on the existing max ID.
     *
     * @param firstName the first name of the user
     * @param lastName  the last name of the user
     * @param age       the age of the user
     * @return the newly created User entity
     * @throws ValidationException if the user data is invalid
     */
    public User addUser(String firstName, String lastName, int age) {
        User newUser = new User(null, firstName, lastName, age);
        Optional<User> result = userRepo.save(newUser);
        if (result.isPresent()) {
            throw new ServiceException("A user with this ID already exists!");
        }
        notifyObservers(new NetworkChangeEvent());
        return newUser;
    }

    /**
     * Updates an existing user's details.
     *
     * @param id the ID of the user to update
     * @param firstName the new first name
     * @param lastName the new last name
     * @param age the new age
     * @return the updated User entity
     * @throws ValidationException if the updated user data is invalid
     * @throws ServiceException if no user with the given ID exists
     */
    public User updateUser(Long id, String firstName, String lastName, int age) {
        User updatedUser = new User(id, firstName, lastName, age);
        Optional<User> result = userRepo.update(updatedUser);
        if (result.isPresent()) {
            throw new ServiceException("User with ID " + id + " does not exist!");
        }
        notifyObservers(new NetworkChangeEvent());
        return updatedUser;
    }

    /**
     * Removes a user from the network by ID.
     * Also deletes all friendships associated with this user.
     *
     * @param id the ID of the user to be removed
     * @return the deleted User entity
     * @throws ServiceException if the user does not exist
     */
    public User removeUser(Long id) {
        User userToDelete = userRepo.findOne(id)
                .orElseThrow(() -> new ServiceException("User with the given ID does not exist!"));

        List<Tuple<Long, Long>> friendshipsToDelete = StreamSupport.stream(friendshipRepo.findAll().spliterator(), false)
                .filter(f -> f.getIdUser1().equals(id) || f.getIdUser2().equals(id))
                .map(Friendship::getId)
                .collect(Collectors.toList());

        friendshipsToDelete.forEach(friendshipRepo::delete);

        User deleted = userRepo.delete(id).orElse(userToDelete);
        notifyObservers(new NetworkChangeEvent());
        return deleted;
    }

    /**
     * Retrieves all users from the network.
     *
     * @return an Iterable containing all User entities
     */
    public Iterable<User> getAllUsers() {
        return userRepo.findAll();
    }

    /**
     * Returns a user based on the ID.
     */
    public User getUser(Long id) {
        return userRepo.findOne(id)
                .orElseThrow(() -> new ServiceException("User with ID " + id + " not found!"));
    }

    /**
     * Retrieves a page of users from the repository.
     *
     * @param pageNumber the zero-based page index, must be >= 0
     * @param pageSize the number of users per page, must be > 0
     * @return a Page containing the users on the requested page and the total user count
     * @throws IllegalArgumentException if pageNumber < 0 or pageSize <= 0
     * @throws ServiceException if the configured repository does not support pagination
     */
    public Page<User> getUsersOnPage(int pageNumber, int pageSize) {
        if (pageNumber < 0 || pageSize <= 0) {
            throw new IllegalArgumentException("Page number must be >= 0 and page size must be > 0!");
        }
        if (userRepo instanceof PagingRepository<Long, User> pagingRepo) {
            return pagingRepo.findAllOnPage(new Pageable(pageNumber, pageSize));
        }
        throw new ServiceException("Pagination is only supported for DATABASE repository!");
    }

    /**
     * Registers a new observer to receive notifications when network data changes.
     *
     * @param observer the observer to add
     */
    @Override
    public void addObserver(Observer<NetworkChangeEvent> observer) {
        observers.add(observer);
    }

    /**
     * Unregisters an existing observer so it no longer receives notifications.
     *
     * @param observer the observer to remove
     */
    @Override
    public void removeObserver(Observer<NetworkChangeEvent> observer) {
        observers.remove(observer);
    }

    /**
     * Notifies all registered observers about a network change event.
     *
     * @param event the event describing the change
     */
    @Override
    public void notifyObservers(NetworkChangeEvent event) {
        observers.forEach(observer -> observer.update(event));
    }

    /**
     * Authenticates a user based on username and password.
     *
     * @param username the user's username
     * @param password the user's password
     * @return the authenticated User entity
     * @throws ServiceException if credentials are empty or invalid
     */
    public User authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new ServiceException("Username and password cannot be empty!");
        }

        Optional<User> foundUser;
        if (userRepo instanceof UserDbRepository dbRepo) {
            foundUser = dbRepo.findByUsername(username.trim());
        } else {
            foundUser = StreamSupport.stream(userRepo.findAll().spliterator(), false)
                    .filter(u -> username.trim().equals(u.getUsername()))
                    .findFirst();
        }

        User user = foundUser.orElseThrow(() -> new ServiceException("Invalid username or password!"));

        if (!password.equals(user.getPassword())) {
            throw new ServiceException("Invalid username or password!");
        }

        return user;
    }
}
