package io.github.trysac.hex_payroll_calculation.bootstrap;

import io.github.trysac.hex_payroll_calculation.adapters.out.memory.InMemoryEmployeeRepository;
import io.github.trysac.hex_payroll_calculation.application.RunPayrollService;
import io.github.trysac.hex_payroll_calculation.application.port.in.RunPayroll;
import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import java.util.List;

/**
 * Wires the default configuration of the payroll use case.
 *
 * <p>Bootstrap is the only layer allowed to see both the application ports and the adapters.
 */
public final class PayrollFactory {

  private PayrollFactory() {}

  /**
   * Wires the in-memory payroll: an in-memory employee repository and the given exporter.
   *
   * @param employees the employees of the payroll
   * @param exporter the outbound payslip exporter
   * @return the ready-to-use inbound port
   */
  public static RunPayroll inMemoryRunPayroll(List<Employee> employees, PayslipExporter exporter) {
    return new RunPayrollService(new InMemoryEmployeeRepository(employees), exporter);
  }
}
