package io.github.trysac.hex_payroll_calculation.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_payroll_calculation.application.port.in.RunPayroll;
import io.github.trysac.hex_payroll_calculation.application.port.out.EmployeeRepository;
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

/** Tests of the use case with hand-written fakes of the ports. */
class RunPayrollServiceTest {

  private static final class FakeRepository implements EmployeeRepository {
    private final List<Employee> employees;

    FakeRepository(List<Employee> employees) {
      this.employees = employees;
    }

    @Override
    public List<Employee> findAll() {
      return employees;
    }
  }

  private static final class CollectingExporter implements PayslipExporter {
    private final List<Payslip> exported = new ArrayList<>();

    @Override
    public void export(Payslip payslip) {
      exported.add(payslip);
    }
  }

  private static final class FailingExporter implements PayslipExporter {
    @Override
    public void export(Payslip payslip) {
      throw new PayrollException("export_failed", "boom");
    }
  }

  /**
   * The use case computes one payslip per employee, exports each one and returns them in repository
   * order; the acceptance case pays 2900.00.
   */
  @Test
  void computesAndExportsOnePayslipPerEmployee() {
    Employee ada =
        new Employee(
            "1",
            "Ada",
            Money.of("3000.00"),
            List.of(new Earning("bonus", Money.of("200.00"))),
            List.of(new Deduction("income tax", Percentage.of("10"))));
    Employee ben = new Employee("2", "Ben", Money.of("1000.00"), List.of(), List.of());
    CollectingExporter exporter = new CollectingExporter();
    RunPayroll payroll = new RunPayrollService(new FakeRepository(List.of(ada, ben)), exporter);
    RunPayroll.Result result =
        payroll.run(
            new RunPayroll.Command(
                new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30))));
    assertEquals(2, result.payslips().size());
    assertEquals(2, exporter.exported.size());
    assertEquals(0, new BigDecimal("2900.00").compareTo(result.payslips().get(0).net().amount()));
    assertSame(result.payslips().get(1), exporter.exported.get(1));
  }

  @Test
  void nullCommandIsRejected() {
    RunPayroll payroll =
        new RunPayrollService(new FakeRepository(List.of()), new CollectingExporter());
    assertThrows(NullPointerException.class, () -> payroll.run(null));
  }

  @Test
  void commandRequiresAPeriod() {
    assertThrows(NullPointerException.class, () -> new RunPayroll.Command(null));
  }

  @Test
  void exporterFailuresPropagate() {
    Employee ada = new Employee("1", "Ada", Money.of("1000.00"), List.of(), List.of());
    RunPayroll payroll =
        new RunPayrollService(new FakeRepository(List.of(ada)), new FailingExporter());
    PayrollException error =
        assertThrows(
            PayrollException.class,
            () ->
                payroll.run(
                    new RunPayroll.Command(
                        new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)))));
    assertEquals("export_failed", error.code());
  }
}
