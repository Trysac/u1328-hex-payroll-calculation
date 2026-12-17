# hex-payroll-calculation

Generic payroll calculation with DDD (earnings and deduction concepts, rules and periods) and a batch adapter that exports Parquet. Maven artifact `io.github.trysac:hex-payroll-calculation`, Java 21, MIT licence. The domain computes payslips from monthly salary, additional earnings and percentage deductions; the Spring Batch adapter runs the same rules as a restartable chunk job and the Parquet adapter writes the payslips. No country's tax tables, no bank payments, no UI.

## Layers

| Package | Role |
| --- | --- |
| `io.github.trysac.hex_payroll_calculation.domain` | Pure Java 21 value objects, aggregates and domain events: `Money`, `Percentage`, `Earning`, `Deduction`, `PayPeriod`, `Employee`, `Payslip`, sealed `PayrollEvent`. Imports only the JDK. |
| `io.github.trysac.hex_payroll_calculation.application` | Inbound port `RunPayroll`, outbound ports `EmployeeRepository` and `PayslipExporter`, and the `RunPayrollService` use case. Imports the domain. |
| `io.github.trysac.hex_payroll_calculation.adapters` | Inbound `EmployeeListItemReader` and `PayrollBatchAdapter` (Spring Batch chunk job, chunk size 5); outbound `ParquetPayslipExporter` and capped `InMemoryEmployeeRepository`. |
| `io.github.trysac.hex_payroll_calculation.bootstrap` | `PayrollFactory` wires the default in-memory configuration. |

## Usage

```java
import io.github.trysac.hex_payroll_calculation.bootstrap.PayrollFactory;
import io.github.trysac.hex_payroll_calculation.application.port.in.RunPayroll;
import io.github.trysac.hex_payroll_calculation.domain.*;
import io.github.trysac.hex_payroll_calculation.adapters.out.parquet.ParquetPayslipExporter;
import java.nio.file.Path; import java.time.LocalDate; import java.util.List;
RunPayroll payroll = PayrollFactory.inMemoryRunPayroll(
  List.of(new Employee("1", "Ada", Money.of("3000.00"), List.of(new Earning("bonus", Money.of("200.00"))), List.of(new Deduction("income tax", Percentage.of("10"))))),
  new ParquetPayslipExporter(Path.of("payslips.parquet")));
RunPayroll.Result result = payroll.run(new RunPayroll.Command(new PayPeriod(LocalDate.of(2025, 6, 1), LocalDate.of(2025, 6, 30))));
```

For this employee the prorated salary base is `3000.00`, gross pay is `3200.00` after the `200.00` bonus, the `10` % deduction is `300.00` of the salary base, and net pay is `2900.00`. A period starting on day `16` of a `30`-day month covers `15/30` of the month, so a `3000.00` salary pays `1500.00` before bonuses and deductions. Close the exporter when finished; it writes plain decimal strings.

## Public API

- `RunPayroll` (`io.github.trysac.hex_payroll_calculation.application.port.in`): `Result run(Command)`. `Command` requires a non-null `PayPeriod`; `Result(List<Payslip>)` copies the list into an unmodifiable list. `PayrollFactory.inMemoryRunPayroll(List<Employee>, PayslipExporter)` returns the wired `RunPayroll`.
- `Money`: `BigDecimal` amount with at most 2 decimal places, from `0` to `1000000000.00`; `of(String)`, `of(BigDecimal)`, `add`, `subtract` (a negative result throws `invalid_money`), `prorate` (fraction `0..1`, HALF_UP to 2 places). Other violations throw `PayrollException` code `invalid_money`.
- `Percentage`: `0..100` with at most 4 decimal places; `of(String)`, `of(BigDecimal)`, `appliedTo(Money)` (HALF_UP to 2 places). Outside `0..100` or more than 4 places throws `InvalidDeductionException` code `invalid_deduction`.
- `Earning(String label, Money amount)`: label must be non-blank and at most 100 characters; otherwise `PayrollException` code `invalid_earning`. Null label or amount throws `NullPointerException`.
- `Deduction(String label, Percentage percentage)`: label must be non-blank and at most 100 characters; otherwise `InvalidDeductionException`. Null percentage throws `NullPointerException`.
- `PayPeriod(LocalDate start, LocalDate end)`: both dates inclusive; end must not be before start and the period must stay in one calendar month, otherwise `PayrollException` code `invalid_period`. `fractionOfMonth()` returns covered days divided by the month length (scale 6, HALF_UP); `yearMonth()` returns `YYYY-MM`.
- `Employee(id, name, monthlySalary, additionalEarnings, deductions)`: id non-blank and at most 64 characters, name non-blank and at most 100 characters, otherwise `PayrollException` code `invalid_employee`. `runPayroll(PayPeriod)` prorates the monthly salary, adds additional earnings without proration, applies every deduction to the prorated salary base, returns a `Payslip` and buffers a `PayrollEvent.PayslipCalculated`; `drainEvents()` returns and clears the buffer. Instances are not thread-safe.
- `Payslip`: immutable; the employee id is non-blank and at most 64 characters, and `net` must equal `gross - totalDeductions`, otherwise `PayrollException` code `invalid_payslip`.
- `PayrollException` exposes `code()`. `InvalidDeductionException` has code `invalid_deduction`. `BlankInputException` extends `IllegalArgumentException` with message `input is blank`. `Text.normalize` strips surrounding whitespace, lower-cases with `Locale.ROOT`, throws `BlankInputException` when nothing remains and `NullPointerException` on null.
- `EmployeeListItemReader`: restartable in-memory reader; persists its index in the step execution context under `employee.index`; `read()` returns null when exhausted.
- `PayrollBatchAdapter`: `CHUNK_SIZE = 5`; `buildJob(jobName, reader, period, exporter)` builds the chunk job; `launch(job)` throws `Exception` when the launcher cannot be initialized or the job fails.
- `ParquetPayslipExporter`: `(Path)` uses `DEFAULT_MAX_ROWS = 100000`; `(Path, int maxRows)` requires a positive limit, otherwise `PayrollException` code `export_overflow`. `export` writes the columns `employee_id`, `period`, `gross`, `deductions`, `net` as decimal strings; reaching the cap throws `export_overflow`; open, write or close I/O failures throw `export_failed`. It does not deduplicate rows.
- `InMemoryEmployeeRepository`: `MAX_EMPLOYEES = 10000`; more employees throw `PayrollException` code `payroll_overflow`; `findAll()` returns an unmodifiable list.

## Limits and options

| Limit / option | Value |
| --- | --- |
| `Money` range and scale | `0` to `1000000000.00`, at most 2 decimal places |
| `Percentage` range and scale | `0` to `100`, at most 4 decimal places |
| Employee id / name | at most 64 / 100 characters, non-blank |
| Earning and deduction label | at most 100 characters, non-blank |
| In-memory employees | at most `10000` |
| Parquet rows | default `100000`; constructor accepts another positive `maxRows` |
| Batch chunk size | fixed `5` |
| Parquet compression | `UNCOMPRESSED`, dictionary encoding disabled |

## How to verify

```bash
mvn test
```

The test suite in `src/test/java` runs the Spring Batch restart test over an in-memory H2 job repository and the Parquet exporter tests; no container and no network are required. See [docs/TESTING.md](docs/TESTING.md) for the test files and what they cover.

## Documentation

- [docs/PROJECT.md](docs/PROJECT.md) - objective, scope and out-of-scope.
- [docs/SECURITY.md](docs/SECURITY.md) - threat model and real limits.
- [docs/TESTING.md](docs/TESTING.md) - the tests that exist.
