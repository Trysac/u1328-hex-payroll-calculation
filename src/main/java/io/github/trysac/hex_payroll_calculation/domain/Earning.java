package io.github.trysac.hex_payroll_calculation.domain;

import java.util.Objects;

/**
 * An earning such as a bonus, an immutable value object.
 *
 * @param label the earning label, a non-blank string of at most 100 characters
 * @param amount the earned amount
 */
public record Earning(String label, Money amount) {

  /**
   * Validates the earning.
   *
   * @param label the earning label, a non-blank string of at most 100 characters
   * @param amount the earned amount
   * @throws PayrollException when the label is blank or longer than 100 characters
   */
  public Earning {
    if (label == null) {
      throw new NullPointerException("label");
    }
    if (label.strip().isEmpty()) {
      throw new PayrollException("invalid_earning", "an earning label must not be blank");
    }
    if (label.length() > 100) {
      throw new PayrollException(
          "invalid_earning", "an earning label must be at most 100 characters");
    }
    Objects.requireNonNull(amount, "amount");
  }
}
