package io.github.trysac.hex_payroll_calculation.adapters.in.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.trysac.hex_payroll_calculation.adapters.out.parquet.ParquetPayslipExporter;
import io.github.trysac.hex_payroll_calculation.adapters.out.parquet.PlainParquetFile;
import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.Deduction;
import io.github.trysac.hex_payroll_calculation.domain.Earning;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.Money;
import io.github.trysac.hex_payroll_calculation.domain.PayPeriod;
import io.github.trysac.hex_payroll_calculation.domain.PayrollException;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import io.github.trysac.hex_payroll_calculation.domain.Percentage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.JdbcJobRepositoryFactoryBean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Integration test of the batch adapter: a Spring Batch job over an H2 job repository restarts
 * after a failure injected on employee 7 of 20 and pays each employee once; the exported Parquet
 * file is read back with 20 rows and the contract columns. Everything runs locally, no container
 * and no network.
 */
class PayrollBatchAdapterTest {

  @Test
  void restartsAfterAFailureAndPaysEachEmployeeOnce() throws Exception {
    DataSource dataSource = dataSource();
    PlatformTransactionManager transactionManager = new DataSourceTransactionManager(dataSource);
    JobRepository jobRepository = jobRepository(dataSource, transactionManager);

    List<Employee> employees = new ArrayList<>();
    employees.add(
        new Employee(
            "1",
            "Ada",
            Money.of("3000.00"),
            List.of(new Earning("bonus", Money.of("200.00"))),
            List.of(new Deduction("income tax", Percentage.of("10")))));
    for (int i = 2; i <= 20; i++) {
      employees.add(
          new Employee(
              String.valueOf(i), "Employee " + i, Money.of("1000.00"), List.of(), List.of()));
    }

    Path file = Files.createTempDirectory("payroll").resolve("payslips.parquet");
    FlakyExporter exporter = new FlakyExporter(new ParquetPayslipExporter(file));
    EmployeeListItemReader reader = new EmployeeListItemReader(employees);
    PayrollBatchAdapter adapter = new PayrollBatchAdapter(jobRepository, transactionManager);
    Job job =
        adapter.buildJob(
            "payrollJob",
            reader,
            new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30)),
            exporter);

    // First run: the exporter fails on employee 7 of 20, the job fails.
    JobExecution failed = adapter.launch(job);
    assertEquals(BatchStatus.FAILED, failed.getStatus());
    // Restart: the job resumes after the last committed chunk and completes.
    exporter.stopFailing();
    JobExecution restarted = adapter.launch(job);
    assertEquals(BatchStatus.COMPLETED, restarted.getStatus());
    exporter.close();

    // Each of the 20 employees was paid exactly once.
    assertEquals(20, exporter.exportedIds.size());
    assertTrue(exporter.exportedIds.values().stream().allMatch(count -> count == 1));
    // The failed chunk was replayed after the restart, so more than the 20 employees were read.
    assertTrue(reader.reads() > 20);

    // The exported Parquet file reads back with 20 rows and the contract columns.
    PlainParquetFile parquet = PlainParquetFile.read(file);
    Set<String> ids = new HashSet<>();
    String netOfEmployee1 = null;
    for (Map<String, String> row : parquet.rows()) {
      ids.add(row.get("employee_id"));
      if ("1".equals(row.get("employee_id"))) {
        assertEquals("2025-06", row.get("period"));
        assertEquals("3200.00", row.get("gross"));
        assertEquals("300.00", row.get("deductions"));
        netOfEmployee1 = row.get("net");
      }
    }
    assertEquals(List.of("employee_id", "period", "gross", "deductions", "net"), parquet.columns());
    assertEquals(20, parquet.numRows());
    assertEquals(20, parquet.rows().size());
    assertEquals(20, ids.size());
    assertEquals("2900.00", netOfEmployee1);
  }

  private static DataSource dataSource() throws Exception {
    JdbcDataSource dataSource = new JdbcDataSource();
    dataSource.setURL("jdbc:h2:mem:payroll;DB_CLOSE_DELAY=-1");
    try (Connection connection = dataSource.getConnection()) {
      try (InputStream schema =
          PayrollBatchAdapterTest.class.getResourceAsStream(
              "/org/springframework/batch/core/schema-h2.sql")) {
        Objects.requireNonNull(schema, "the Spring Batch H2 schema must be on the classpath");
        ScriptUtils.executeSqlScript(connection, new ByteArrayResource(schema.readAllBytes()));
      }
    }
    return dataSource;
  }

  private static JobRepository jobRepository(
      DataSource dataSource, PlatformTransactionManager transactionManager) throws Exception {
    JdbcJobRepositoryFactoryBean factory = new JdbcJobRepositoryFactoryBean();
    factory.setDataSource(dataSource);
    factory.setTransactionManager(transactionManager);
    factory.afterPropertiesSet();
    return Objects.requireNonNull(factory.getObject(), "job repository");
  }

  /**
   * Exporter that fails on employee 7 while enabled and is idempotent per payslip, so the replay of
   * a rolled-back chunk after a restart still pays each employee once.
   */
  private static final class FlakyExporter implements PayslipExporter {

    private final PayslipExporter delegate;
    private final Map<String, Integer> exportedIds = new LinkedHashMap<>();
    private boolean failing = true;

    FlakyExporter(PayslipExporter delegate) {
      this.delegate = delegate;
    }

    void stopFailing() {
      failing = false;
    }

    @Override
    public void export(Payslip payslip) {
      if (exportedIds.containsKey(payslip.employeeId())) {
        return;
      }
      if (failing && "7".equals(payslip.employeeId())) {
        throw new PayrollException("export_failed", "injected failure on employee 7 of 20");
      }
      exportedIds.merge(payslip.employeeId(), 1, Integer::sum);
      delegate.export(payslip);
    }

    void close() throws Exception {
      ((AutoCloseable) delegate).close();
    }
  }
}
