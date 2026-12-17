package io.github.trysac.hex_payroll_calculation.application;

import io.github.trysac.hex_payroll_calculation.application.port.in.RunPayroll;
import io.github.trysac.hex_payroll_calculation.application.port.out.EmployeeRepository;
import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The use case behind the {@link RunPayroll} inbound port.
 *
 * <p>All payroll rules live in the domain; this service only orchestrates the repository, the
 * domain and the exporter.
 */
public final class RunPayrollService implements RunPayroll {

  private final EmployeeRepository repository;
  private final PayslipExporter exporter;

  /**
   * Creates the use case.
   *
   * @param repository the outbound employee repository
   * @param exporter the outbound payslip exporter
   */
  public RunPayrollService(EmployeeRepository repository, PayslipExporter exporter) {
    this.repository = Objects.requireNonNull(repository, "repository");
    this.exporter = Objects.requireNonNull(exporter, "exporter");
  }

  /**
   * Runs the payroll for the commanded period.
   *
   * @param command the command carrying the period to pay
   * @return the payslips, one per employee, in repository order
   */
  @Override
  public Result run(Command command) {
    Objects.requireNonNull(command, "command");
    List<Payslip> payslips = new ArrayList<>();
    for (Employee employee : repository.findAll()) {
      Payslip payslip = employee.runPayroll(command.period());
      exporter.export(payslip);
      payslips.add(payslip);
    }
    return new Result(payslips);
  }
}
