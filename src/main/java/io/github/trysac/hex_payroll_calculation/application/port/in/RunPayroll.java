package io.github.trysac.hex_payroll_calculation.application.port.in;

import io.github.trysac.hex_payroll_calculation.domain.PayPeriod;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import java.util.List;
import java.util.Objects;

/**
 * Inbound port: run the payroll for one pay period.
 *
 * <p>The use case computes one payslip per employee of the repository, exports each payslip through
 * the {@code PayslipExporter} port and returns all payslips in repository order.
 */
public interface RunPayroll {

  /**
   * Runs the payroll.
   *
   * @param command the command carrying the period to pay
   * @return the payslips, one per employee, in repository order
   */
  Result run(Command command);

  /**
   * The command carrying the period to pay.
   *
   * @param period the pay period
   */
  record Command(PayPeriod period) {

    /**
     * Validates the command.
     *
     * @param period the pay period
     */
    public Command {
      Objects.requireNonNull(period, "period");
    }
  }

  /**
   * The payslips computed by the run.
   *
   * @param payslips the payslips, one per employee
   */
  record Result(List<Payslip> payslips) {

    /**
     * Copies the payslips into an unmodifiable list.
     *
     * @param payslips the payslips of the run
     */
    public Result {
      payslips = List.copyOf(payslips);
    }
  }
}
