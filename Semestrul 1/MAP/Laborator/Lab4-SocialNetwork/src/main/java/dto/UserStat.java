package dto;

import domain.User;

/**
 * R2: Represents a user and their total number of friends.
 *
 * @param user the User entity
 * @param nrPrieteni the total number of friends
 */
public record UserStat(User user, long nrPrieteni) {
}