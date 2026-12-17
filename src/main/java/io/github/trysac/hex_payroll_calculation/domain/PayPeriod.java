package io.github.trysac.hex_payroll_calculation.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A pay period inside one calendar month, an immutable value object.
 *
 * @param start the first day of the period, inclusive
 * @param end the last day of the period, inclusive, never before {@code start}
 */
public record PayPeriod(LocalDate start, LocalDate end) {

  /**
   * Validates the period.
   *
   * @param start the first day of the period, inclusive
   * @param end the last day of the period, inclusive
   * @throws PayrollException when the end is before the start or the period crosses a month
   */
  public PayPeriod {
    Objects.requireNonNull(start, "start");
    Objects.requireNonNull(end, "end");
    if (end.isBefore(start)) {
      throw new PayrollException(
          "invalid_period", "the pay period end must not be before its start");
    }
    if (start.getYear() != end.getYear() || start.getMonth() != end.getMonth()) {
      throw new PayrollException(
          "invalid_period", "a pay period must stay inside one calendar month");
    }
  }

  /**
   * Returns the fraction of the month the period covers, for example {@code 15/30} for a period
   * starting on day 16 of a 30-day month.
   *
   * @return the covered fraction, between 0 and 1
   */
  public BigDecimal fractionOfMonth() {
    long coveredDays = start.datesUntil(end.plusDays(1)).count();
    return BigDecimal.valueOf(coveredDays)
        .divide(BigDecimal.valueOf(start.lengthOfMonth()), 6, RoundingMode.HALF_UP);
  }

  /**
   * Returns the year and month of the period, for example {@code "2025-06"}.
   *
   * @return the year-month label
   */
  public String yearMonth() {
    return start.getYear() + "-" + "%02d".formatted(start.getMonthValue());
  }
}
