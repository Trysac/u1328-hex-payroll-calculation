package io.github.trysac.hex_payroll_calculation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the value objects and their validation rules. */
class ValueObjectsTest {

  @Test
  void moneyRejectsMoreThanTwoDecimalPlaces() {
    PayrollException error = assertThrows(PayrollException.class, () -> Money.of("10.123"));
    assertEquals("invalid_money", error.code());
  }

  @Test
  void moneyRejectsNegativeAmounts() {
    PayrollException error = assertThrows(PayrollException.class, () -> Money.of("-1.00"));
    assertEquals("invalid_money", error.code());
  }

  @Test
  void moneyRejectsAmountsAboveTheMaximum() {
    PayrollException error = assertThrows(PayrollException.class, () -> Money.of("1000000000.01"));
    assertEquals("invalid_money", error.code());
  }

  @Test
  void moneyRejectsNull() {
    assertThrows(NullPointerException.class, () -> Money.of((String) null));
  }

  @Test
  void moneyAddsAndSubtracts() {
    assertEquals(Money.of("3200.00"), Money.of("3000.00").add(Money.of("200.00")));
    assertEquals(Money.of("2800.00"), Money.of("3000.00").subtract(Money.of("200.00")));
  }

  @Test
  void moneyRefusesANegativeDifference() {
    PayrollException error =
        assertThrows(PayrollException.class, () -> Money.of("100.00").subtract(Money.of("200.00")));
    assertEquals("invalid_money", error.code());
  }

  @Test
  void moneyProratesWithHalfUpRounding() {
    assertEquals(Money.of("1500.00"), Money.of("3000.00").prorate(new BigDecimal("0.5")));
    PayrollException error =
        assertThrows(PayrollException.class, () -> Money.of("1.00").prorate(new BigDecimal("1.5")));
    assertEquals("invalid_period", error.code());
  }

  @Test
  void percentageOutsideZeroToHundredThrowsInvalidDeduction() {
    assertThrows(InvalidDeductionException.class, () -> Percentage.of("101"));
    assertThrows(InvalidDeductionException.class, () -> Percentage.of("-0.5"));
  }

  @Test
  void percentageAcceptsTheBoundaries() {
    Percentage.of("0");
    Percentage.of("100");
  }

  @Test
  void percentageAppliesHalfUp() {
    assertEquals(Money.of("300.00"), Percentage.of("10").appliedTo(Money.of("3000.00")));
    assertEquals(Money.of("100.00"), Percentage.of("10").appliedTo(Money.of("999.99")));
  }

  @Test
  void percentageRejectsMoreThanFourDecimalPlaces() {
    assertThrows(InvalidDeductionException.class, () -> Percentage.of("10.12345"));
  }

  @Test
  void deductionRequiresALabel() {
    assertThrows(InvalidDeductionException.class, () -> new Deduction(" ", Percentage.of("10")));
    assertThrows(
        InvalidDeductionException.class, () -> new Deduction("x".repeat(101), Percentage.of("10")));
    assertThrows(NullPointerException.class, () -> new Deduction("tax", null));
  }

  @Test
  void earningRequiresALabel() {
    PayrollException error =
        assertThrows(PayrollException.class, () -> new Earning("", Money.of("1.00")));
    assertEquals("invalid_earning", error.code());
  }

  @Test
  void payPeriodStaysInsideOneCalendarMonth() {
    PayrollException reversed =
        assertThrows(
            PayrollException.class,
            () -> new PayPeriod(LocalDate.of(2025, 6, 2), LocalDate.of(2025, 6, 1)));
    assertEquals("invalid_period", reversed.code());
    assertThrows(
        PayrollException.class,
        () -> new PayPeriod(LocalDate.of(2025, 6, 15), LocalDate.of(2025, 7, 15)));
    assertThrows(NullPointerException.class, () -> new PayPeriod(null, LocalDate.of(2025, 6, 1)));
  }

  @Test
  void payPeriodComputesTheFractionOfTheMonth() {
    PayPeriod half = new PayPeriod(LocalDate.of(2025, 6, 16), LocalDate.of(2025, 6, 30));
    assertEquals(0, new BigDecimal("0.5").compareTo(half.fractionOfMonth()));
    PayPeriod full = new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30));
    assertEquals(0, BigDecimal.ONE.compareTo(full.fractionOfMonth()));
    assertEquals("2025-06", full.yearMonth());
  }

  @Test
  void employeeValidatesItsIdentity() {
    assertThrows(
        PayrollException.class,
        () -> new Employee("", "Ada", Money.of("1.00"), List.of(), List.of()));
    assertThrows(
        PayrollException.class,
        () -> new Employee("x".repeat(65), "Ada", Money.of("1.00"), List.of(), List.of()));
    assertThrows(
        PayrollException.class,
        () -> new Employee("1", " ", Money.of("1.00"), List.of(), List.of()));
    assertThrows(
        NullPointerException.class, () -> new Employee("1", "Ada", null, List.of(), List.of()));
  }

  @Test
  void payslipRequiresAnEmployeeId() {
    PayrollException error =
        assertThrows(
            PayrollException.class,
            () ->
                new Payslip(
                    "",
                    new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)),
                    List.of(),
                    List.of(),
                    Money.of("0.00"),
                    Money.of("0.00"),
                    Money.of("0.00")));
    assertEquals("invalid_payslip", error.code());
  }
}
