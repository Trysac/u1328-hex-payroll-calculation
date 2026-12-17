package io.github.trysac.hex_payroll_calculation.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An employee of the payroll, the aggregate root of the payroll calculation.
 *
 * <p>The employee owns the payroll rules: it prorates the monthly salary over the pay period, adds
 * additional earnings, applies percentage deductions to the prorated salary base and raises a
 * {@link PayrollEvent.PayslipCalculated} event for every calculated payslip. Instances are not
 * thread-safe.
 */
public final class Employee {

  private final String id;
  private final String name;
  private final Money monthlySalary;
  private final List<Earning> additionalEarnings;
  private final List<Deduction> deductions;
  private final List<PayrollEvent> events = new ArrayList<>();

  /**
   * Creates an employee.
   *
   * @param id the employee id, a non-blank string of at most 64 characters
   * @param name the employee name, a non-blank string of at most 100 characters
   * @param monthlySalary the full monthly salary
   * @param additionalEarnings extra earnings such as bonuses, applied without proration
   * @param deductions percentage deductions, applied to the prorated salary base
   * @throws PayrollException when the id or the name is invalid
   */
  public Employee(
      String id,
      String name,
      Money monthlySalary,
      List<Earning> additionalEarnings,
      List<Deduction> deductions) {
    if (id == null) {
      throw new NullPointerException("id");
    }
    if (id.strip().isEmpty() || id.length() > 64) {
      throw new PayrollException(
          "invalid_employee",
          "the employee id must be a non-blank string of at most 64 characters");
    }
    if (name == null) {
      throw new NullPointerException("name");
    }
    if (name.strip().isEmpty() || name.length() > 100) {
      throw new PayrollException(
          "invalid_employee",
          "the employee name must be a non-blank string of at most 100 characters");
    }
    this.id = id;
    this.name = name;
    this.monthlySalary = Objects.requireNonNull(monthlySalary, "monthlySalary");
    this.additionalEarnings =
        List.copyOf(Objects.requireNonNull(additionalEarnings, "additionalEarnings"));
    this.deductions = List.copyOf(Objects.requireNonNull(deductions, "deductions"));
  }

  /**
   * Returns the employee id.
   *
   * @return the employee id
   */
  public String id() {
    return id;
  }

  /**
   * Returns the employee name.
   *
   * @return the employee name
   */
  public String name() {
    return name;
  }

  /**
   * Returns the full monthly salary.
   *
   * @return the monthly salary
   */
  public Money monthlySalary() {
    return monthlySalary;
  }

  /**
   * Returns the additional earnings such as bonuses.
   *
   * @return an unmodifiable list of the additional earnings
   */
  public List<Earning> additionalEarnings() {
    return additionalEarnings;
  }

  /**
   * Returns the percentage deductions.
   *
   * @return an unmodifiable list of the deductions
   */
  public List<Deduction> deductions() {
    return deductions;
  }

  /**
   * Runs the payroll rules for one pay period and returns the resulting payslip.
   *
   * <p>Gross pay is the prorated salary plus the additional earnings; every percentage deduction
   * applies to the prorated salary base; net pay is gross minus deductions and never negative.
   *
   * @param period the pay period to pay
   * @return the payslip of this employee for the period
   */
  public Payslip runPayroll(PayPeriod period) {
    Objects.requireNonNull(period, "period");
    Money salaryBase = monthlySalary.prorate(period.fractionOfMonth());
    Money gross = salaryBase;
    for (Earning earning : additionalEarnings) {
      gross = gross.add(earning.amount());
    }
    Money totalDeductions = new Money(BigDecimal.ZERO);
    for (Deduction deduction : deductions) {
      totalDeductions = totalDeductions.add(deduction.percentage().appliedTo(salaryBase));
    }
    Money net = gross.subtract(totalDeductions);
    List<Earning> allEarnings = new ArrayList<>();
    allEarnings.add(new Earning("salary", salaryBase));
    allEarnings.addAll(additionalEarnings);
    Payslip payslip = new Payslip(id, period, allEarnings, deductions, gross, totalDeductions, net);
    events.add(new PayrollEvent.PayslipCalculated(payslip));
    return payslip;
  }

  /**
   * Returns the events raised since the last call and clears them.
   *
   * @return an unmodifiable list of the drained events
   */
  public List<PayrollEvent> drainEvents() {
    List<PayrollEvent> drained = List.copyOf(events);
    events.clear();
    return drained;
  }
}
