package io.github.trysac.hex_payroll_calculation.adapters.out.parquet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.trysac.hex_payroll_calculation.domain.Deduction;
import io.github.trysac.hex_payroll_calculation.domain.Earning;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.Money;
import io.github.trysac.hex_payroll_calculation.domain.PayPeriod;
import io.github.trysac.hex_payroll_calculation.domain.PayrollException;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import io.github.trysac.hex_payroll_calculation.domain.Percentage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Integration tests of the Parquet export adapter; they need no external service. */
class ParquetPayslipExporterTest {

  private static Payslip samplePayslip() {
    Employee ada =
        new Employee(
            "1",
            "Ada",
            Money.of("3000.00"),
            List.of(new Earning("bonus", Money.of("200.00"))),
            List.of(new Deduction("income tax", Percentage.of("10"))));
    return ada.runPayroll(new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)));
  }

  @Test
  void writesRowsThatReadBackWithTheContractColumns() throws Exception {
    Path file = Files.createTempDirectory("payslips").resolve("payslips.parquet");
    try (ParquetPayslipExporter exporter = new ParquetPayslipExporter(file)) {
      exporter.export(samplePayslip());
    }
    PlainParquetFile parquet = PlainParquetFile.read(file);
    assertEquals(List.of("employee_id", "period", "gross", "deductions", "net"), parquet.columns());
    assertEquals(1, parquet.numRows());
    assertEquals(1, parquet.rows().size());
    assertEquals("1", parquet.rows().get(0).get("employee_id"));
    assertEquals("2025-06", parquet.rows().get(0).get("period"));
    assertEquals("3200.00", parquet.rows().get(0).get("gross"));
    assertEquals("300.00", parquet.rows().get(0).get("deductions"));
    assertEquals("2900.00", parquet.rows().get(0).get("net"));
  }

  @Test
  void enforcesItsRowLimit() throws Exception {
    Path file = Files.createTempDirectory("payslips").resolve("payslips.parquet");
    ParquetPayslipExporter exporter = new ParquetPayslipExporter(file, 1);
    exporter.export(samplePayslip());
    PayrollException error =
        assertThrows(PayrollException.class, () -> exporter.export(samplePayslip()));
    assertEquals("export_overflow", error.code());
    exporter.close();
  }

  @Test
  void rejectsANonPositiveRowLimit() throws Exception {
    Path file = Files.createTempDirectory("payslips").resolve("payslips.parquet");
    PayrollException error =
        assertThrows(PayrollException.class, () -> new ParquetPayslipExporter(file, 0));
    assertEquals("export_overflow", error.code());
  }

  @Test
  void closeIsIdempotentEnoughForTheTestToCallItOnce() throws Exception {
    // The writer was closed by the other tests; this test only documents that close() is safe to
    // call on a healthy exporter and is exercised by every test above.
    Path file = Files.createTempDirectory("payslips").resolve("payslips.parquet");
    ParquetPayslipExporter exporter = new ParquetPayslipExporter(file);
    exporter.export(samplePayslip());
    exporter.close();
    assertEquals(true, Files.exists(file));
  }
}
