package io.github.trysac.hex_payroll_calculation.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable monetary amount with exactly two decimal places.
 *
 * <p>Money is a domain value object: it validates its scale and range in the compact constructor.
 *
 * @param amount the amount, at most two decimal places, between 0 and {@link #MAX_AMOUNT}
 */
public record Money(BigDecimal amount) {

  /** The largest amount this value object accepts. */
  public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000.00");

  /**
   * Validates the amount.
   *
   * @param amount the amount, at most two decimal places, never negative or above the maximum
   * @throws PayrollException when the amount has more than two decimal places, is negative or
   *     exceeds {@link #MAX_AMOUNT}
   */
  public Money {
    Objects.requireNonNull(amount, "amount");
    if (amount.scale() > 2) {
      throw new PayrollException("invalid_money", "money supports at most 2 decimal places");
    }
    if (amount.signum() < 0) {
      throw new PayrollException("invalid_money", "money must not be negative");
    }
    if (amount.compareTo(MAX_AMOUNT) > 0) {
      throw new PayrollException("invalid_money", "money exceeds the maximum supported amount");
    }
    amount = amount.setScale(2, RoundingMode.UNNECESSARY);
  }

  /**
   * Parses a decimal string such as {@code "3000.00"}.
   *
   * @param value the decimal string
   * @return the money amount
   */
  public static Money of(String value) {
    return new Money(new BigDecimal(value));
  }

  /**
   * Wraps a {@link BigDecimal}.
   *
   * @param value the amount
   * @return the money amount
   */
  public static Money of(BigDecimal value) {
    return new Money(value);
  }

  /**
   * Adds two amounts.
   *
   * @param other the amount to add
   * @return the sum, still at two decimal places
   */
  public Money add(Money other) {
    Objects.requireNonNull(other, "other");
    return new Money(amount.add(other.amount));
  }

  /**
   * Subtracts an amount, refusing a negative result.
   *
   * @param other the amount to subtract
   * @return the difference
   * @throws PayrollException when the difference would be negative
   */
  public Money subtract(Money other) {
    Objects.requireNonNull(other, "other");
    BigDecimal result = amount.subtract(other.amount);
    if (result.signum() < 0) {
      throw new PayrollException("invalid_money", "the subtraction result would be negative");
    }
    return new Money(result);
  }

  /**
   * Prorates the amount by a fraction between 0 and 1, rounding half up to two decimal places.
   *
   * @param fraction the fraction of the amount to pay
   * @return the prorated amount
   * @throws PayrollException when the fraction is outside 0 to 1
   */
  public Money prorate(BigDecimal fraction) {
    Objects.requireNonNull(fraction, "fraction");
    if (fraction.signum() < 0 || fraction.compareTo(BigDecimal.ONE) > 0) {
      throw new PayrollException(
          "invalid_period", "the proration fraction must be between 0 and 1");
    }
    return new Money(amount.multiply(fraction).setScale(2, RoundingMode.HALF_UP));
  }
}
