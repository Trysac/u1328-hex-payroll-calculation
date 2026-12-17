package io.github.trysac.hex_payroll_calculation.domain;

/** Domain events raised by the payroll aggregates. */
public sealed interface PayrollEvent {

  /**
   * Raised after an employee's payslip has been calculated.
   *
   * @param payslip the calculated payslip
   */
  record PayslipCalculated(Payslip payslip) implements PayrollEvent {

    /**
     * Validates the event.
     *
     * @param payslip the calculated payslip
     */
    public PayslipCalculated {
      java.util.Objects.requireNonNull(payslip, "payslip");
    }
  }
}
