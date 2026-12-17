# Single Maven module with top-level packages as hexagonal layers

Status: accepted (generated, pending human review)

## Context

The build file is fixed to exactly one Maven module, but the payroll library must follow a hexagonal (ports and adapters) architecture with a framework-free domain, use cases and ports in an application layer, inbound and outbound adapters, and a bootstrap that wires everything. Dependencies must always point inward.

## Decision

Represent the four layers as top-level packages under the base package io.github.trysac.hex_payroll_calculation: domain (pure Java 21, JDK imports only), application (use cases plus inbound and outbound ports as interfaces), adapters (inbound Spring Batch job, outbound Parquet exporter and in-memory repository) and bootstrap (wiring). ArchUnit tests in src/test enforce the dependency rules in every build.

## Consequences

No multi-module build is needed and the factory-owned pom.xml stays untouched. The layer boundaries are enforced mechanically by ArchUnit instead of by module visibility, so discipline is required when adding packages. The domain can be tested without Spring or any container, and adapters can be replaced without touching the core.
