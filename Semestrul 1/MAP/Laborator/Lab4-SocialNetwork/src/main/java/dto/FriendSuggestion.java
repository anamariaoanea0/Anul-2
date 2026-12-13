package dto;

import domain.User;

/**
 * R3: Represents a friend suggestion along with the count of mutual friends.
 *
 * @param user the suggested User entity
 * @param mutualFriends the number of mutual friends with the current user
 */
public record FriendSuggestion(User user, long mutualFriends) {
}