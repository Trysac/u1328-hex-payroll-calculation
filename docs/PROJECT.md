# Project record

## Objective

Generic payroll calculation with DDD (earnings and deduction concepts, rules and periods) and a batch adapter that exports Parquet.

## Scope

- Single Maven module. Top-level packages are `domain`, `application`, `adapters` and `bootstrap`; dependencies point inward: the domain imports only the JDK, the application imports the domain, and adapters/bootstrap import application and domain.
- Domain: `Money`, `Percentage`, `Earning`, `Deduction`, `PayPeriod`, `Employee`, `Payslip` and sealed `PayrollEvent`; invariants live in compact constructors and aggregate methods. `Employee.runPayroll` prorates the monthly salary by `PayPeriod.fractionOfMonth`, adds additional earnings, applies percentage deductions to the prorated salary base, returns a `Payslip` and buffers a `PayslipCalculated` event.
- Application: inbound port `RunPayroll` with `Command` and `Result`; outbound ports `EmployeeRepository` and `PayslipExporter`; `RunPayrollService` orchestrates the repository, the domain and the exporter.
- Adapters: `EmployeeListItemReader` restartable in-memory reader; `PayrollBatchAdapter` Spring Batch chunk job with chunk size 5 over a caller-supplied `JobRepository` and transaction manager; `ParquetPayslipExporter` Parquet writer; `InMemoryEmployeeRepository` capped at 10,000 employees.
- Bootstrap: `PayrollFactory.inMemoryRunPayroll(List<Employee>, PayslipExporter)` wires the default in-memory configuration.
- Public API named by the specification: use case `RunPayroll`; value objects `Earning`, `Deduction`, `PayPeriod`; port `PayslipExporter`; supporting domain, adapter and bootstrap types are documented in [README.md](../README.md).
- Tests present in the provided tree: the Spring Batch restart and Parquet read-back integration test and the Parquet exporter integration tests; see [TESTING.md](TESTING.md).

## Out of scope

- Real tax tables of any country.
- Bank payments.
- A UI.
- Country-specific payroll rules.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 3050093 / 294009 |
| Hours (human) | pending measurement |
| Cost (USD) | 2.1433 |

## Factory run u1328 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-17 | generation | glm-5.3 | yes | 1265 | 128000 | 0 | 5120 | 0.5663 |
| 2026-12-17 | generation | glm-5.3 | yes | 1265 | 57345 | 0 | 5120 | 0.2554 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 73607 | 8101 | 0 | 262336 | 0.2069 |
| 2026-12-17 | fix-2 | glm-5.3 | no | 73829 | 7845 | 0 | 261376 | 0.2058 |
| 2026-12-17 | fix-3 | glm-5.3 | no | 83291 | 4102 | 0 | 245632 | 0.1985 |
| 2026-12-17 | fix-4 | glm-5.3 | no | 189309 | 37125 | 0 | 509760 | 0.5609 |
| 2026-12-17 | audit | deepseek-v4.1-flash-1017 | no | 247046 | 36766 | 0 | 1067520 | 0.1246 |
| 2026-12-17 | docs | deepseek-v4.1-flash-1017 | no | 23617 | 14725 | 0 | 0 | 0.0248 |

Total: $2.1433. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-1 |
| Generation model | glm-5.3 |
| Generation effort | low |
| Fix rounds | 0 |
| Elapsed (queue to ready) | 896.4 min |

| Round | Gate results |
|---|---|
| 0 | format ok, lint failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 1 | format ok, lint ok, semgrep ok, tests failed |
| 2 | format ok, lint failed |
| 3 | format ok, lint ok, semgrep ok, tests failed |
| 4 | format ok, lint ok, semgrep ok, tests failed |
| 5 | run by hand on 2026-12-26, on Linux: every gate ok |
