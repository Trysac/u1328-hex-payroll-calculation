# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- Spring Batch 6.1 and Spring Framework 7 (GHSA-96vf-qc2m-7q49). An application that uses `PayrollBatchAdapter` must move to them too.

### Added

- feat: hexagonal payroll domain (earnings, deductions, pay periods), RunPayroll use case, restartable Spring Batch adapter with an H2 job repository and Parquet export
- Initial project structure from the factory utility template.
