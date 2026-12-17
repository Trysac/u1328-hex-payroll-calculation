package io.github.trysac.hex_payroll_calculation.domain;

/**
 * Raised when a deduction is invalid, for example a percentage outside 0 to 100.
 *
 * <p>Carries the stable code {@code invalid_deduction}.
 */
public class InvalidDeductionException extends PayrollException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the error.
   *
   * @param message the human-readable message
   */
  public InvalidDeductionException(String message) {
    super("invalid_deduction", message);
  }
}
