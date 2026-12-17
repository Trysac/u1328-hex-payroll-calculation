package io.github.trysac.hex_payroll_calculation.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_payroll_calculation.adapters.out.memory.InMemoryEmployeeRepository;
import io.github.trysac.hex_payroll_calculation.application.port.in.RunPayroll;
import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.Deduction;
import io.github.trysac.hex_payroll_calculation.domain.Earning;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.Money;
import io.github.trysac.hex_payroll_calculation.domain.PayPeriod;
import io.github.trysac.hex_payroll_calculation.domain.PayrollException;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import io.github.trysac.hex_payroll_calculation.domain.Percentage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of the bootstrap wiring. */
class PayrollFactoryTest {

  private static final class CollectingExporter implements PayslipExporter {
    private final List<Payslip> exported = new ArrayList<>();

    @Override
    public void export(Payslip payslip) {
      exported.add(payslip);
    }
  }

  @Test
  void wiresAnInMemoryRunPayrollUseCase() {
    CollectingExporter exporter = new CollectingExporter();
    RunPayroll payroll =
        PayrollFactory.inMemoryRunPayroll(
            List.of(
                new Employee(
                    "1",
                    "Ada",
                    Money.of("3000.00"),
                    List.of(new Earning("bonus", Money.of("200.00"))),
                    List.of(new Deduction("income tax", Percentage.of("10"))))),
            exporter);
    RunPayroll.Result result =
        payroll.run(
            new RunPayroll.Command(
                new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30))));
    assertEquals(0, new BigDecimal("2900.00").compareTo(result.payslips().get(0).net().amount()));
    assertEquals(1, exporter.exported.size());
  }

  @Test
  void inMemoryRepositoryCapsItsSize() {
    List<Employee> employees = new ArrayList<>();
    for (int i = 0; i <= InMemoryEmployeeRepository.MAX_EMPLOYEES; i++) {
      employees.add(
          new Employee("e" + i, "Employee " + i, Money.of("1000.00"), List.of(), List.of()));
    }
    PayrollException error =
        assertThrows(
            PayrollException.class,
            () -> PayrollFactory.inMemoryRunPayroll(employees, new CollectingExporter()));
    assertEquals("payroll_overflow", error.code());
  }
}
