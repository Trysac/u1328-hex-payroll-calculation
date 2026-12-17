package io.github.trysac.hex_payroll_calculation.domain;

import java.util.Objects;

/**
 * A percentage deduction, an immutable value object.
 *
 * @param label the deduction label, a non-blank string of at most 100 characters
 * @param percentage the deduction percentage, between 0 and 100
 */
public record Deduction(String label, Percentage percentage) {

  /**
   * Validates the deduction.
   *
   * @param label the deduction label, a non-blank string of at most 100 characters
   * @param percentage the deduction percentage, between 0 and 100
   * @throws InvalidDeductionException when the label is blank or longer than 100 characters
   */
  public Deduction {
    if (label == null) {
      throw new NullPointerException("label");
    }
    if (label.strip().isEmpty()) {
      throw new InvalidDeductionException("a deduction label must not be blank");
    }
    if (label.length() > 100) {
      throw new InvalidDeductionException("a deduction label must be at most 100 characters");
    }
    Objects.requireNonNull(percentage, "percentage");
  }
}
