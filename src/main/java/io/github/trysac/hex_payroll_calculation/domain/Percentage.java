package io.github.trysac.hex_payroll_calculation.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable percentage between 0 and 100 with at most four decimal places.
 *
 * @param value the percentage, between 0 and 100 inclusive
 */
public record Percentage(BigDecimal value) {

  private static final BigDecimal HUNDRED = new BigDecimal("100");

  /**
   * Validates the percentage.
   *
   * @param value the percentage, between 0 and 100 inclusive, at most four decimal places
   * @throws InvalidDeductionException when the value is outside 0 to 100 or too precise
   */
  public Percentage {
    Objects.requireNonNull(value, "value");
    if (value.scale() > 4) {
      throw new InvalidDeductionException(
          "a deduction percentage supports at most 4 decimal places");
    }
    if (value.signum() < 0 || value.compareTo(HUNDRED) > 0) {
      throw new InvalidDeductionException("a deduction percentage must be between 0 and 100");
    }
  }

  /**
   * Parses a decimal string such as {@code "10"}.
   *
   * @param value the decimal string
   * @return the percentage
   */
  public static Percentage of(String value) {
    return new Percentage(new BigDecimal(value));
  }

  /**
   * Wraps a {@link BigDecimal}.
   *
   * @param value the percentage
   * @return the percentage
   */
  public static Percentage of(BigDecimal value) {
    return new Percentage(value);
  }

  /**
   * Applies the percentage to a base amount, rounding half up to two decimal places.
   *
   * @param base the base amount
   * @return the percentage of the base
   */
  public Money appliedTo(Money base) {
    Objects.requireNonNull(base, "base");
    return new Money(base.amount().multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP));
  }
}
