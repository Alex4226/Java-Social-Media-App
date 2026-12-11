package domain.reports;

import java.time.YearMonth;

/**
 * Number of new friendships of the current user in a given month (R4).
 *
 * @param month the month
 * @param count the number of friendships created in that month
 */
public record MonthlyCount(YearMonth month, long count) {
}
