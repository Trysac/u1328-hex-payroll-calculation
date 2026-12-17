package io.github.trysac.hex_payroll_calculation.adapters.out.memory;

import io.github.trysac.hex_payroll_calculation.application.port.out.EmployeeRepository;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.PayrollException;
import java.util.List;
import java.util.Objects;

/**
 * Outbound adapter that keeps the employees in memory.
 *
 * <p>The store is capped: it refuses more than {@link #MAX_EMPLOYEES} entries.
 */
public final class InMemoryEmployeeRepository implements EmployeeRepository {

  /** Maximum number of employees the in-memory store accepts. */
  public static final int MAX_EMPLOYEES = 10_000;

  private final List<Employee> employees;

  /**
   * Creates the store.
   *
   * @param employees the employees of the payroll, at most {@link #MAX_EMPLOYEES}
   * @throws PayrollException when more than {@link #MAX_EMPLOYEES} employees are given
   */
  public InMemoryEmployeeRepository(List<Employee> employees) {
    Objects.requireNonNull(employees, "employees");
    if (employees.size() > MAX_EMPLOYEES) {
      throw new PayrollException(
          "payroll_overflow",
          "the in-memory store accepts at most " + MAX_EMPLOYEES + " employees");
    }
    this.employees = List.copyOf(employees);
  }

  /**
   * Returns every employee of the payroll.
   *
   * @return an unmodifiable list of the employees
   */
  @Override
  public List<Employee> findAll() {
    return employees;
  }
}
