# Domain model (dominio)

The domain of this library is generic payroll calculation. Despite the file name (kept for
compatibility with the project record), this document is in English.

## Ubiquitous language

| Term | Meaning |
| --- | --- |
| **Employee** | The aggregate root: a person with a monthly salary, additional earnings and percentage deductions. |
| **Earning** | A value object: a labelled amount added to the pay, such as a bonus. |
| **Deduction** | A value object: a labelled percentage between 0 and 100 withheld from the pay. |
| **Salary base** | The monthly salary prorated over the pay period; percentage deductions apply to it. |
| **Pay period** | A value object: a date range inside one calendar month. |
| **Proration** | The fraction of the month the period covers, for example `15/30` when starting on day 16 of a 30-day month. |
| **Payslip** | The immutable result of running the payroll for one employee and one period. |
| **Domain event** | A fact raised by an aggregate, here `PayslipCalculated`. |

## Aggregates and invariants

### Employee (aggregate root)

- The id is a non-blank string of at most 64 characters; the name is non-blank and at most 100
  characters.
- The monthly salary is a valid `Money` (two decimal places, `0` to `1000000000.00`).
- The earnings and deductions are immutable, never null.
- `runPayroll` is the only way to compute a payslip: gross = prorated salary + additional
  earnings; every percentage deduction applies to the prorated salary base; net = gross minus
  deductions and is never negative (deductions can never exceed the salary base, and bonuses are
  never deducted).
- Every successful run raises exactly one `PayslipCalculated` event; events are drained by the
  caller, never pushed from inside the aggregate.

### Payslip (aggregate)

- The net pay always equals gross minus deductions; a payslip with an inconsistent net is
  rejected.
- Earnings and deductions are copied into unmodifiable lists.

### Value objects

- `Money`: exactly two decimal places, never negative, capped at `1000000000.00`; subtraction
  refuses a negative result; proration rounds half up.
- `Percentage`: between `0` and `100` inclusive, at most four decimal places; a value outside the
  range throws `InvalidDeductionException`.
- `Earning`, `Deduction`: non-blank labels of at most 100 characters.
- `PayPeriod`: inside one calendar month, end never before start.

## Domain rules (hand-computable)

1. Gross pay = prorated salary + additional earnings.
2. Percentage deductions apply to the prorated salary base only, so a `3000.00` salary with a `10`
   % deduction and a `200.00` bonus pays `2900.00` (`3000.00 - 300.00 + 200.00`).
3. A period starting on day `16` of a `30`-day month covers `15/30` of the salary: `1500.00` for
   `3000.00`.
4. Net pay = gross pay - deductions, rounded half up to two decimal places, never negative.

The rules are generic: no country's tax tables, no bank payments, no UI.

## Context map

- **Core domain (this library)**: `domain` package, pure Java 21, no framework imports.
- **Application**: the `RunPayroll` use case with the inbound port `RunPayroll` and the outbound
  ports `EmployeeRepository` (source of employees) and `PayslipExporter` (export of payslips).
- **Adapters (inbound)**: `PayrollBatchAdapter`, a restartable Spring Batch chunk job over an H2
  job repository; `EmployeeListItemReader`, a restartable in-memory reader.
- **Adapters (outbound)**: `ParquetPayslipExporter` (Parquet file with the columns `employee_id`,
  `period`, `gross`, `deductions`, `net`) and the capped `InMemoryEmployeeRepository`.
- **Bootstrap**: `PayrollFactory` wires the default in-memory configuration.

Dependencies always point inward: domain imports nothing outside the JDK; application imports
only domain; adapters and bootstrap may import application and domain. ArchUnit tests enforce
these boundaries in every build.
