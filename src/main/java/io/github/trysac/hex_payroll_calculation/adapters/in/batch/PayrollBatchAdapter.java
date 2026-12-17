package io.github.trysac.hex_payroll_calculation.adapters.in.batch;

import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.Employee;
import io.github.trysac.hex_payroll_calculation.domain.PayPeriod;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import java.util.Objects;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.ItemWriter;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Inbound adapter that runs the payroll as a restartable Spring Batch chunk job.
 *
 * <p>The job holds no business rules: the processor delegates to {@link Employee#runPayroll} and
 * the writer delegates to the {@code PayslipExporter} port. With a persistent {@link JobRepository}
 * (for example backed by H2) a failed run restarts after the last committed chunk.
 */
public final class PayrollBatchAdapter {

  /** Chunk size of the payroll step. */
  public static final int CHUNK_SIZE = 5;

  private final JobRepository jobRepository;
  private final PlatformTransactionManager transactionManager;

  /**
   * Creates the adapter.
   *
   * @param jobRepository the persistent job repository
   * @param transactionManager the transaction manager of the job repository
   */
  public PayrollBatchAdapter(
      JobRepository jobRepository, PlatformTransactionManager transactionManager) {
    this.jobRepository = Objects.requireNonNull(jobRepository, "jobRepository");
    this.transactionManager = Objects.requireNonNull(transactionManager, "transactionManager");
  }

  /**
   * Builds the payroll job.
   *
   * @param jobName the job name
   * @param reader the restartable employee reader
   * @param period the pay period to pay
   * @param exporter the outbound payslip exporter
   * @return the job
   */
  public Job buildJob(
      String jobName, EmployeeListItemReader reader, PayPeriod period, PayslipExporter exporter) {
    Objects.requireNonNull(jobName, "jobName");
    Objects.requireNonNull(reader, "reader");
    Objects.requireNonNull(period, "period");
    Objects.requireNonNull(exporter, "exporter");
    ItemProcessor<Employee, Payslip> processor = employee -> employee.runPayroll(period);
    ItemWriter<Payslip> writer =
        chunk -> {
          for (Payslip payslip : chunk) {
            exporter.export(payslip);
          }
        };
    var step =
        new StepBuilder("payrollStep", jobRepository)
            .<Employee, Payslip>chunk(CHUNK_SIZE, transactionManager)
            .reader(reader)
            .processor(processor)
            .writer(writer)
            .build();
    return new JobBuilder(jobName, jobRepository).start(step).build();
  }

  /**
   * Launches the job; launching a failed job again restarts it after the last committed chunk.
   *
   * @param job the job to launch
   * @return the job execution
   * @throws Exception when the launcher cannot be initialized or the job fails
   */
  public JobExecution launch(Job job) throws Exception {
    Objects.requireNonNull(job, "job");
    TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
    launcher.setJobRepository(jobRepository);
    launcher.afterPropertiesSet();
    return launcher.run(job, new JobParameters());
  }
}
