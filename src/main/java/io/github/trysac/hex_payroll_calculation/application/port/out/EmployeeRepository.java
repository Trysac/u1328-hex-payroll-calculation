package io.github.trysac.hex_payroll_calculation.application.port.out;

import io.github.trysac.hex_payroll_calculation.domain.Employee;
import java.util.List;

/**
 * Outbound port: the source of the employees of a payroll run.
 *
 * <p>Implementations are persistence adapters; the application layer never depends on a concrete
 * store.
 */
public interface EmployeeRepository {

  /**
   * Returns every employee of the payroll.
   *
   * @return the employees, in the order they are paid
   */
  List<Employee> findAll();
}
