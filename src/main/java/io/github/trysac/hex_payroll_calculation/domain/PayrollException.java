package io.github.trysac.hex_payroll_calculation.domain;

/**
 * Base error of this library with a stable machine-readable code.
 *
 * <p>Messages never contain secrets and quote at most a short prefix of the offending input.
 */
public class PayrollException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String code;

  /**
   * Creates the error.
   *
   * @param code the stable machine-readable code, for example {@code invalid_money}
   * @param message the human-readable message
   * @throws IllegalArgumentException when {@code code} is null or blank
   */
  public PayrollException(String code, String message) {
    super(message);
    if (code == null || code.isBlank()) {
      throw new IllegalArgumentException("code must not be blank");
    }
    this.code = code;
  }

  /**
   * Returns the stable machine-readable code of this error.
   *
   * @return the code, for example {@code invalid_money}
   */
  public String code() {
    return code;
  }
}
