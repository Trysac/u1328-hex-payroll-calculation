package io.github.trysac.hex_payroll_calculation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

/** Property tests of the payroll invariants. */
class PayrollPropertyTest {

  /**
   * The net pay always equals gross minus deductions and is never negative.
   *
   * @param salary an arbitrary salary
   * @param percentage an arbitrary deduction percentage
   */
  @Property
  void netAlwaysEqualsGrossMinusDeductions(
      @ForAll("salaries") BigDecimal salary, @ForAll("percentages") BigDecimal percentage) {
    Employee employee =
        new Employee(
            "1",
            "Ada",
            new Money(salary),
            List.of(),
            List.of(new Deduction("income tax", new Percentage(percentage))));
    Payslip payslip =
        employee.runPayroll(new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)));
    assertEquals(
        payslip.gross().amount().subtract(payslip.totalDeductions().amount()),
        payslip.net().amount());
    assertTrue(payslip.net().amount().signum() >= 0);
  }

  /**
   * A prorated salary never exceeds the full monthly salary.
   *
   * @param salary an arbitrary salary
   * @param day an arbitrary start day of June
   */
  @Property
  void proratedSalaryNeverExceedsTheMonthlySalary(
      @ForAll("salaries") BigDecimal salary, @ForAll("days") int day) {
    Employee employee = new Employee("1", "Ada", new Money(salary), List.of(), List.of());
    Payslip payslip =
        employee.runPayroll(new PayPeriod(LocalDate.of(2025, 6, day), LocalDate.of(2025, 6, 30)));
    assertTrue(payslip.gross().amount().compareTo(salary) <= 0);
  }

  @Provide
  Arbitrary<BigDecimal> salaries() {
    return Arbitraries.bigDecimals()
        .between(BigDecimal.ZERO, new BigDecimal("100000"))
        .map(value -> value.setScale(2, RoundingMode.HALF_UP));
  }

  @Provide
  Arbitrary<BigDecimal> percentages() {
    return Arbitraries.bigDecimals()
        .between(BigDecimal.ZERO, new BigDecimal("100"))
        .map(value -> value.setScale(2, RoundingMode.HALF_UP));
  }

  @Provide
  Arbitrary<Integer> days() {
    return Arbitraries.integers().between(1, 30);
  }
}
