package io.github.trysac.hex_payroll_calculation.adapters.in.batch;

import io.github.trysac.hex_payroll_calculation.domain.Employee;
import java.util.List;
import java.util.Objects;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemStreamReader;

/**
 * Restartable in-memory reader over the employees of one payroll run.
 *
 * <p>The reader persists its index in the step execution context, so a restarted job resumes after
 * the last committed chunk instead of re-reading the employees that were already paid.
 */
public final class EmployeeListItemReader implements ItemStreamReader<Employee> {

  static final String INDEX_KEY = "employee.index";

  private final List<Employee> employees;
  private int index;
  private int reads;

  /**
   * Creates the reader.
   *
   * @param employees the employees to read, in pay order
   */
  public EmployeeListItemReader(List<Employee> employees) {
    this.employees = List.copyOf(Objects.requireNonNull(employees, "employees"));
  }

  /**
   * Reads the next employee.
   *
   * @return the next employee, or null when the list is exhausted
   */
  @Override
  public Employee read() {
    reads++;
    return index < employees.size() ? employees.get(index++) : null;
  }

  /**
   * Restores the read position saved by a previous, failed execution.
   *
   * @param executionContext the step execution context
   */
  @Override
  public void open(ExecutionContext executionContext) {
    Objects.requireNonNull(executionContext, "executionContext");
    if (executionContext.containsKey(INDEX_KEY)) {
      index = executionContext.getInt(INDEX_KEY);
    }
  }

  /**
   * Saves the read position for a restart.
   *
   * @param executionContext the step execution context
   */
  @Override
  public void update(ExecutionContext executionContext) {
    Objects.requireNonNull(executionContext, "executionContext");
    executionContext.putInt(INDEX_KEY, index);
  }

  /** Releases resources; the reader holds none. */
  @Override
  public void close() {}

  /**
   * Returns the number of read calls, including the re-reads after a restart.
   *
   * @return the total number of read calls
   */
  int reads() {
    return reads;
  }
}
