package dto;

import java.time.YearMonth;

/**
 * R4: Represents the number of new friendships created in a specific month.
 *
 * @param month the year and month
 * @param count the number of friendships created in that month
 */
public record MonthStat(YearMonth month, long count) {
}