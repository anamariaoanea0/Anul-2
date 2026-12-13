package service;

import domain.FriendRequest;
import domain.Friendship;
import domain.Tuple;
import domain.User;
import dto.*;
import repository.Repository;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Service responsible for computing user reports and network statistics using Java Streams.
 */
public class RaportService {
    private final Repository<Long, User> userRepo;
    private final Repository<Tuple<Long, Long>, Friendship> friendshipRepo;
    private final Repository<Long, FriendRequest> requestRepo;

    /**
     * Constructs a new RaportService with the required repositories.
     *
     * @param userRepo repository for users
     * @param friendshipRepo repository for friendships
     * @param requestRepo repository for friend requests
     */
    public RaportService(Repository<Long, User> userRepo, Repository<Tuple<Long, Long>, Friendship> friendshipRepo, Repository<Long, FriendRequest> requestRepo) {
        this.userRepo = userRepo;
        this.friendshipRepo = friendshipRepo;
        this.requestRepo = requestRepo;
    }

    private Map<Long, User> loadUsersMap() {
        return StreamSupport.stream(userRepo.findAll().spliterator(), false)
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private String formatUser(Map<Long, User> usersMap, Long id) {
        User u = usersMap.get(id);
        return u != null ? u.getFirstName() + " " + u.getLastName() + " (ID: " + id + ")" : "User #" + id;
    }

    /**
     * R1: Retrieves the chronological history of friendships created and friend requests
     * sent or received by a user within a given time period.
     *
     * @param userId the ID of the current user
     * @param from the start timestamp of the period (inclusive)
     * @param to the end timestamp of the period (inclusive)
     * @return a chronologically sorted list of HistoryEvent records
     * @throws IllegalArgumentException if userId, from, or to is null, or if from is after to
     */
    public List<HistoryEvent> getHistoryBetween(Long userId, LocalDateTime from, LocalDateTime to) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null!");
        }
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid period: start date must not be after end date and both must be selected!");
        }

        Map<Long, User> usersMap = loadUsersMap();

        Stream<HistoryEvent> friendshipEvents = StreamSupport.stream(friendshipRepo.findAll().spliterator(), false)
                .filter(f -> f.getIdUser1().equals(userId) || f.getIdUser2().equals(userId))
                .filter(f -> !f.getDate().isBefore(from) && !f.getDate().isAfter(to))
                .map(f -> {
                    Long friendId = f.getIdUser1().equals(userId) ? f.getIdUser2() : f.getIdUser1();
                    return new HistoryEvent(f.getDate(), "Friendship", formatUser(usersMap, friendId), "ACTIVE");
                });

        Stream<HistoryEvent> requestEvents = StreamSupport.stream(requestRepo.findAll().spliterator(), false)
                .filter(r -> r.getFrom().equals(userId) || r.getTo().equals(userId))
                .filter(r -> !r.getDate().isBefore(from) && !r.getDate().isAfter(to))
                .map(r -> {
                    boolean isSent = r.getFrom().equals(userId);
                    Long otherId = isSent ? r.getTo() : r.getFrom();
                    String type = isSent ? "Sent Request" : "Received Request";
                    return new HistoryEvent(r.getDate(), type, formatUser(usersMap, otherId), r.getStatus().name());
                });

        return Stream.concat(friendshipEvents, requestEvents)
                .sorted(Comparator.comparing(HistoryEvent::date))
                .collect(Collectors.toList());
    }

    /**
     * R2: Computes the top N users ordered descending by friend count, and ascending by name on ties.
     *
     * @param n the maximum number of users to return, must be positive
     * @return a list of at most N UserStat records
     * @throws IllegalArgumentException if n is not positive
     */
    public List<UserStat> getTopUsers(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("N must be a positive integer!");
        }

        Map<Long, Long> friendCounts = StreamSupport.stream(friendshipRepo.findAll().spliterator(), false)
                .flatMap(f -> Stream.of(f.getIdUser1(), f.getIdUser2()))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        return StreamSupport.stream(userRepo.findAll().spliterator(), false)
                .map(u -> new UserStat(u, friendCounts.getOrDefault(u.getId(), 0L)))
                .sorted(Comparator.comparingLong(UserStat::nrPrieteni).reversed()
                        .thenComparing(stat -> stat.user().getFirstName())
                        .thenComparing(stat -> stat.user().getLastName()))
                .limit(n)
                .collect(Collectors.toList());
    }

    /**
     * R3: Computes friend suggestions (friends of friends who are not already friends with the user),
     * ordered descending by the number of mutual friends.
     *
     * @param userId the ID of the current user
     * @return a list of FriendSuggestion records sorted descending by mutual friends count
     * @throws IllegalArgumentException if userId is null
     */
    public List<FriendSuggestion> getFriendSuggestions(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null!");
        }

        Map<Long, User> usersMap = loadUsersMap();

        Map<Long, Set<Long>> adjacencyMap = StreamSupport.stream(friendshipRepo.findAll().spliterator(), false)
                .flatMap(f -> Stream.of(
                        Map.entry(f.getIdUser1(), f.getIdUser2()),
                        Map.entry(f.getIdUser2(), f.getIdUser1())
                ))
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toSet())
                ));

        Set<Long> directFriends = adjacencyMap.getOrDefault(userId, Collections.emptySet());

        return directFriends.stream()
                .flatMap(friendId -> adjacencyMap.getOrDefault(friendId, Collections.emptySet()).stream())
                .filter(candidateId -> !candidateId.equals(userId) && !directFriends.contains(candidateId))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .filter(e -> usersMap.containsKey(e.getKey()))
                .map(e -> new FriendSuggestion(usersMap.get(e.getKey()), e.getValue()))
                .sorted(Comparator.comparingLong(FriendSuggestion::mutualFriends).reversed()
                        .thenComparing(s -> s.user().getFirstName())
                        .thenComparing(s -> s.user().getLastName()))
                .collect(Collectors.toList());
    }

    /**
     * R4: Counts the friend requests involving the given user grouped by request status.
     *
     * @param userId the ID of the current user
     * @return a list of RequestStatusStat records
     * @throws IllegalArgumentException if userId is null
     */
    public List<RequestStatusStat> getRequestsByStatus(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null!");
        }

        return StreamSupport.stream(requestRepo.findAll().spliterator(), false)
                .filter(r -> r.getFrom().equals(userId) || r.getTo().equals(userId))
                .collect(Collectors.groupingBy(
                        FriendRequest::getStatus,
                        TreeMap::new,
                        Collectors.counting()
                ))
                .entrySet().stream()
                .map(e -> new RequestStatusStat(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /**
     * R4: Counts the new friendships created by the given user per calendar month, sorted chronologically.
     *
     * @param userId the ID of the current user
     * @return a chronologically ordered list of MonthStat records
     * @throws IllegalArgumentException if userId is null
     */
    public List<MonthStat> getFriendshipsPerMonth(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null!");
        }

        return StreamSupport.stream(friendshipRepo.findAll().spliterator(), false)
                .filter(f -> f.getIdUser1().equals(userId) || f.getIdUser2().equals(userId))
                .collect(Collectors.groupingBy(
                        f -> YearMonth.from(f.getDate()),
                        TreeMap::new,
                        Collectors.counting()
                ))
                .entrySet().stream()
                .map(e -> new MonthStat(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }
}