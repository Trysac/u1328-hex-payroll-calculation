# Security notes

## Threat model

`io.github.trysac:hex-payroll-calculation` is a Java library with local computation and a Parquet file writer. It has no network access, no authentication or authorization, no secret storage and no shell execution. Batch persistence is supplied by the caller as a Spring Batch `JobRepository`; the library does not configure or secure that repository.

Defended:

- Invalid domain input is rejected with `PayrollException` or `InvalidDeductionException` and stable codes: `invalid_money` (more than 2 decimal places, negative, above `1000000000.00`), `invalid_period` (end before start, crossing months, proration fraction outside `0..1`), `invalid_employee` (blank id/name, id over 64 or name over 100 characters), `invalid_earning` (blank label or over 100 characters), `invalid_deduction` (blank label, over 100 characters, percentage outside `0..100` or more than 4 decimal places), `invalid_payslip` (bad employee id, net not equal to gross minus deductions), `payroll_overflow` (more than 10,000 employees in `InMemoryEmployeeRepository`), `export_overflow` (non-positive Parquet row limit or row cap reached), `export_failed` (Parquet open, write or close I/O).
- Null arguments are rejected with `NullPointerException`, except `Text.normalize`, which throws `BlankInputException` for blank trimmed input with message `input is blank`.
- `Payslip` enforces `net = gross - totalDeductions`; `Money.subtract` throws `invalid_money` instead of producing a negative amount.
- `ParquetPayslipExporter` caps rows at `100000` by default and writes uncompressed, non-dictionary plain pages; monetary values are plain decimal strings, not encrypted.

Not defended:

- Caller-controlled file paths are written as given; there is no path traversal, symlink, permission, disk-full or secure-deletion protection.
- Parquet output is not encrypted and contains employee id, period, gross, deductions and net in plain text.
- `ParquetPayslipExporter` does not deduplicate rows. Restart safety in a batch job depends on an idempotent `PayslipExporter` implementation; the port documents this requirement and the batch test uses a wrapper.
- `Employee` is not thread-safe; no concurrency control is provided. Domain value objects are immutable.
- `PlainParquetFile` is a test-only minimal reader for this project's plain uncompressed files; it is not hardened against hostile Parquet input.
- The library does not validate or protect the Spring Batch `JobRepository`, its database credentials or the transaction manager supplied by the caller.

## Publishing

Releases are git tags; publishing to Maven Central needs a namespace account and a signing key, which are never stored in the repository.

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
