package io.github.trysac.hex_payroll_calculation.domain;

import java.util.List;
import java.util.Objects;

/**
 * The payslip of one employee for one pay period, an immutable aggregate.
 *
 * <p>The invariant is that the net pay always equals gross minus deductions.
 *
 * @param employeeId the employee id, a non-blank string of at most 64 characters
 * @param period the pay period
 * @param earnings the earnings of the period, starting with the prorated salary
 * @param deductions the deductions of the period
 * @param gross the gross pay
 * @param totalDeductions the sum of all deductions
 * @param net the net pay, exactly gross minus deductions
 */
public record Payslip(
    String employeeId,
    PayPeriod period,
    List<Earning> earnings,
    List<Deduction> deductions,
    Money gross,
    Money totalDeductions,
    Money net) {

  /**
   * Validates the payslip.
   *
   * @param employeeId the employee id, a non-blank string of at most 64 characters
   * @param period the pay period
   * @param earnings the earnings of the period
   * @param deductions the deductions of the period
   * @param gross the gross pay
   * @param totalDeductions the sum of all deductions
   * @param net the net pay
   * @throws PayrollException when the employee id is invalid or the net pay is inconsistent
   */
  public Payslip {
    if (employeeId == null) {
      throw new NullPointerException("employeeId");
    }
    if (employeeId.strip().isEmpty() || employeeId.length() > 64) {
      throw new PayrollException(
          "invalid_payslip", "the employee id must be a non-blank string of at most 64 characters");
    }
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(gross, "gross");
    Objects.requireNonNull(totalDeductions, "totalDeductions");
    Objects.requireNonNull(net, "net");
    earnings = List.copyOf(earnings);
    deductions = List.copyOf(deductions);
    if (net.amount().compareTo(gross.amount().subtract(totalDeductions.amount())) != 0) {
      throw new PayrollException(
          "invalid_payslip", "the net pay must equal gross minus deductions");
    }
  }
}
