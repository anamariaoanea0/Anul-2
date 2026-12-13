package dto;

import domain.FriendRequestStatus;

/**
 * R4: Represents the count of friend requests for a specific status.
 *
 * @param status the friend request status
 * @param count the total number of requests with this status
 */
public record RequestStatusStat(FriendRequestStatus status, long count) {
}