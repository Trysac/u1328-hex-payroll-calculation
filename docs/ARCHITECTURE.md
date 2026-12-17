# Architecture

## Overview

`hex-payroll-calculation` is a single Maven module whose public API is the payroll domain, the
`RunPayroll` use case, the `PayslipExporter` port and the adapters that ship with it. The build
file is fixed to one module, so the hexagonal layers are top-level packages under
`io.github.trysac.hex_payroll_calculation`.

## Layers and the dependency rule

| Package | Role | May import |
| --- | --- | --- |
| `domain` | Value objects, aggregates, domain events, domain errors. Pure Java 21. | JDK only. |
| `application` | Use cases; inbound and outbound ports as interfaces. | `domain`, JDK. |
| `adapters` | Inbound (Spring Batch job, restartable reader) and outbound (Parquet exporter, in-memory repository) adapters. | `application`, `domain`, frameworks. |
| `bootstrap` | Wiring and startup (`PayrollFactory`). | Everything above. |

Dependencies always point inward. `ArchitectureTest` (ArchUnit) enforces in every test run: the
domain is free of frameworks, the application depends only on the domain, the ports are
interfaces, and adapters are never called by the domain or the application.

## Design decisions

- **Single module, packages as layers.** The factory owns `pom.xml`, so the four layers live as
  top-level packages instead of Maven modules; ArchUnit replaces module visibility as the
  enforcement mechanism. (Recorded as the ADR of this change.)
- **Chosen adapters.** Inbound: Spring Batch (`spring-batch-core`) with a chunk-oriented step of
  size 5 and an H2 job repository, because a persistent job repository gives restartability for
  free: a failed run resumes after the last committed chunk. Outbound: `parquet-avro` over
  `hadoop-common` for the export (columnar, schema-checked, no country-specific format) and a
  capped in-memory repository for the default configuration.
- **Event handling.** Aggregates raise domain events through a sealed interface
  (`PayrollEvent` permits `PayslipCalculated`); events are buffered in the aggregate and drained
  by the caller, so no caller's failure or cancellation can be inherited by a later run, and no
  event bus dependency exists in the core.
- **Restart semantics.** The batch reader persists its index in the step execution context; the
  payslip exporter is idempotent per payslip, so the replay of a rolled-back chunk after a
  restart still pays each employee exactly once.
- **Limits.** `Money` is capped at `1000000000.00` with two decimal places; `Percentage` accepts
  at most four decimal places; the in-memory repository holds at most 10,000 employees; the
  Parquet export holds at most 100,000 rows. All violations raise `PayrollException` (or its
  subclass `InvalidDeductionException`) with a stable machine-readable code.

## Testing

- Domain tests (including jqwik properties) use no Spring and no container and are fast.
- Application tests use hand-written fakes of the ports.
- Adapter tests are integration tests that run locally: the Spring Batch restart test uses an
  in-memory H2 database and a temporary Parquet file, so no Docker and no network are needed.
- ArchUnit tests enforce the layer rules on every run.
