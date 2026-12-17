# Testing

## Running

```sh
mvn test
```

The provided test tree has JUnit 5 tests under `src/test/java/io/github/trysac/hex_payroll_calculation/`. No test requires Docker, a container or network; the batch test uses an in-memory H2 database and temporary files.

## Policy

- Tests exercise the public API and the adapters as shipped. `PayrollBatchAdapterTest` asserts batch status, exported employee counts, reader read count and the Parquet read-back; `ParquetPayslipExporterTest` asserts exported columns/values, row-limit errors and non-positive row-limit rejection.
- Assertions use JUnit 5 `assertEquals`, `assertTrue` and `assertThrows`; error codes are checked where the code defines them.
- No domain unit tests, property tests, ArchUnit tests or external-service tests are present in the provided code tree.

## Tiers

Only a local integration tier exists in the provided code: the Spring Batch/H2 test and the Parquet exporter tests run with `mvn test`. There is no CI-only tier, no `@Tag("conformance")` test and no Docker/Testcontainers test in this tree.

## Layout

- `src/test/java/io/github/trysac/hex_payroll_calculation/adapters/in/batch/PayrollBatchAdapterTest.java` - builds 20 employees, injects a failure on employee 7, verifies the first run is `FAILED`, the restart is `COMPLETED`, each employee is exported once, the reader reads more than 20 employees, and the Parquet file has 20 rows with columns `employee_id`, `period`, `gross`, `deductions`, `net`; employee 1 has gross `3200.00`, deductions `300.00` and net `2900.00`.
- `src/test/java/io/github/trysac/hex_payroll_calculation/adapters/out/parquet/ParquetPayslipExporterTest.java` - writes a sample payslip and reads it back; enforces a row limit of 1 (`export_overflow`); rejects a non-positive row limit; checks that close leaves the file present.
- `src/test/java/io/github/trysac/hex_payroll_calculation/adapters/out/parquet/PlainParquetFile.java` - test helper, not production code; minimal parser for the plain, uncompressed Parquet files written by `ParquetPayslipExporter`, used to read rows and columns back.
- No `src/test/resources/fixtures/` directory is present in the provided tree.
