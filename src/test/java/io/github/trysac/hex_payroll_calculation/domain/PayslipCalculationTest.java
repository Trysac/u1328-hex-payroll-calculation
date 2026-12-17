package io.github.trysac.hex_payroll_calculation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Hand-computed acceptance cases of the payroll rules.
 *
 * <p>Every case documents its hand computation: gross = prorated salary + additional earnings,
 * deductions = percentage of the prorated salary base, net = gross - deductions.
 */
class PayslipCalculationTest {

  private static PayPeriod period(String start, String end) {
    return new PayPeriod(LocalDate.parse(start), LocalDate.parse(end));
  }

  private static void assertAmount(String expected, Money actual) {
    assertEquals(
        0,
        new BigDecimal(expected).compareTo(actual.amount()),
        "expected " + expected + " but got " + actual.amount().toPlainString());
  }

  /**
   * Ten hand-computed cases.
   *
   * @param salary the monthly salary
   * @param percentage the deduction percentage
   * @param bonus the bonus earning
   * @param start the first day of the period
   * @param end the last day of the period
   * @param gross the expected gross pay
   * @param deductions the expected total deductions
   * @param net the expected net pay
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        // 3000.00 - 10% of 3000.00 (300.00) + 200.00 bonus = 2900.00
        "3000.00|10|200.00|2025-06-01|2025-06-30|3200.00|300.00|2900.00",
        // 15/30 of 3000.00 = 1500.00 (period starting on day 16 of a 30-day month)
        "3000.00|0|0.00|2025-06-16|2025-06-30|1500.00|0.00|1500.00",
        // no deductions: net = salary
        "2500.00|0|0.00|2025-06-01|2025-06-30|2500.00|0.00|2500.00",
        // 5% of 1000.00 = 50.00
        "1000.00|5|0.00|2025-06-01|2025-06-30|1000.00|50.00|950.00",
        // 100% of the salary base is deducted: net = 0.00
        "2000.00|100|0.00|2025-06-01|2025-06-30|2000.00|2000.00|0.00",
        // bonus only: 1200.00 + 50.00 = 1250.00
        "1200.00|0|50.00|2025-06-01|2025-06-30|1250.00|0.00|1250.00",
        // 15% of 3000.00 = 450.00
        "3000.00|15|0.00|2025-06-01|2025-06-30|3000.00|450.00|2550.00",
        // 10% of 999.99 = 99.999, rounded half up to 100.00
        "999.99|10|0.00|2025-06-01|2025-06-30|999.99|100.00|899.99",
        // 14/28 of 1500.00 = 750.00 (February 2025 has 28 days)
        "1500.00|0|0.00|2025-02-01|2025-02-14|750.00|0.00|750.00",
        // 15/30 of 3000.00 = 1500.00 (April has 30 days)
        "3000.00|0|0.00|2025-04-16|2025-04-30|1500.00|0.00|1500.00"
      })
  void handComputedCases(
      String salary,
      String percentage,
      String bonus,
      String start,
      String end,
      String gross,
      String deductions,
      String net) {
    Employee employee =
        new Employee(
            "1",
            "Ada",
            Money.of(salary),
            List.of(new Earning("bonus", Money.of(bonus))),
            List.of(new Deduction("income tax", Percentage.of(percentage))));
    Payslip payslip = employee.runPayroll(period(start, end));
    assertAmount(gross, payslip.gross());
    assertAmount(deductions, payslip.totalDeductions());
    assertAmount(net, payslip.net());
    assertEquals(2, payslip.net().amount().scale());
  }

  /** Two deductions of 10% and 5% both apply to the salary base: 450.00 of 3000.00. */
  @Test
  void twoDeductionsBothApplyToTheSalaryBase() {
    Employee employee =
        new Employee(
            "1",
            "Ada",
            Money.of("3000.00"),
            List.of(),
            List.of(
                new Deduction("income tax", Percentage.of("10")),
                new Deduction("social insurance", Percentage.of("5"))));
    Payslip payslip = employee.runPayroll(period("2025-06-01", "2025-06-30"));
    assertAmount("450.00", payslip.totalDeductions());
    assertAmount("2550.00", payslip.net());
  }

  /** One PayslipCalculated event is raised per run and drained exactly once. */
  @Test
  void raisesOnePayslipCalculatedEventPerRun() {
    Employee employee = new Employee("1", "Ada", Money.of("3000.00"), List.of(), List.of());
    Payslip payslip = employee.runPayroll(period("2025-06-01", "2025-06-30"));
    List<PayrollEvent> events = employee.drainEvents();
    assertEquals(1, events.size());
    PayrollEvent.PayslipCalculated event = (PayrollEvent.PayslipCalculated) events.get(0);
    assertSame(payslip, event.payslip());
    assertTrue(employee.drainEvents().isEmpty());
  }

  /** A payslip whose net pay does not equal gross minus deductions is rejected. */
  @Test
  void payslipRejectsAnInconsistentNet() {
    PayrollException error =
        assertThrows(
            PayrollException.class,
            () ->
                new Payslip(
                    "1",
                    period("2025-06-01", "2025-06-30"),
                    List.of(),
                    List.of(),
                    Money.of("3000.00"),
                    Money.of("300.00"),
                    Money.of("2600.00")));
    assertEquals("invalid_payslip", error.code());
  }
}
