package io.github.trysac.hex_payroll_calculation.application.port.out;

import io.github.trysac.hex_payroll_calculation.domain.Payslip;

/**
 * Outbound port: export one calculated payslip.
 *
 * <p>Implementations are outbound adapters such as the Parquet exporter. Implementations that
 * buffer data must be idempotent per payslip so a restarted batch run pays each employee once.
 */
public interface PayslipExporter {

  /**
   * Exports one payslip.
   *
   * @param payslip the payslip to export
   */
  void export(Payslip payslip);
}
