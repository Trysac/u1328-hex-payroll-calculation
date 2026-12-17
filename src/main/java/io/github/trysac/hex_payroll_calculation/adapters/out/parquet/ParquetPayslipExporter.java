package io.github.trysac.hex_payroll_calculation.adapters.out.parquet;

import io.github.trysac.hex_payroll_calculation.application.port.out.PayslipExporter;
import io.github.trysac.hex_payroll_calculation.domain.PayrollException;
import io.github.trysac.hex_payroll_calculation.domain.Payslip;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.parquet.avro.AvroParquetWriter;
import org.apache.parquet.hadoop.ParquetWriter;
import org.apache.parquet.hadoop.metadata.CompressionCodecName;

/**
 * Outbound adapter that exports payslips to a Parquet file.
 *
 * <p>Each row carries the columns {@code employee_id}, {@code period}, {@code gross}, {@code
 * deductions} and {@code net}; monetary values are written as plain decimal strings. The number of
 * exported rows is capped.
 */
public final class ParquetPayslipExporter implements PayslipExporter, AutoCloseable {

  /** Default cap on exported rows. */
  public static final int DEFAULT_MAX_ROWS = 100_000;

  private static final Schema ROW_SCHEMA =
      SchemaBuilder.record("PayslipRow")
          .namespace("io.github.trysac.hex_payroll_calculation")
          .fields()
          .requiredString("employee_id")
          .requiredString("period")
          .requiredString("gross")
          .requiredString("deductions")
          .requiredString("net")
          .endRecord();

  private final ParquetWriter<GenericRecord> writer;
  private final int maxRows;
  private int rows;

  /**
   * Creates the exporter with the default row cap.
   *
   * @param file the Parquet file to write
   */
  public ParquetPayslipExporter(Path file) {
    this(file, DEFAULT_MAX_ROWS);
  }

  /**
   * Creates the exporter.
   *
   * @param file the Parquet file to write
   * @param maxRows the maximum number of exported rows
   * @throws PayrollException when the file cannot be opened or the row limit is not positive
   */
  public ParquetPayslipExporter(Path file, int maxRows) {
    Objects.requireNonNull(file, "file");
    if (maxRows < 1) {
      throw new PayrollException("export_overflow", "the row limit must be positive");
    }
    this.maxRows = maxRows;
    try {
      org.apache.hadoop.conf.Configuration configuration =
          new org.apache.hadoop.conf.Configuration();
      this.writer =
          AvroParquetWriter.<GenericRecord>builder(
                  org.apache.parquet.hadoop.util.HadoopOutputFile.fromPath(
                      new org.apache.hadoop.fs.Path(file.toAbsolutePath().toUri()), configuration))
              .withSchema(ROW_SCHEMA)
              .withCompressionCodec(CompressionCodecName.UNCOMPRESSED)
              // Plain, uncompressed pages keep the file readable with the dependency set of this
              // library, which has no hadoop-mapreduce-client-core for the Parquet readers.
              .withDictionaryEncoding(false)
              .build();
    } catch (IOException e) {
      throw new PayrollException(
          "export_failed", "cannot open the Parquet export file: " + e.getMessage());
    }
  }

  /**
   * Writes one payslip row.
   *
   * @param payslip the payslip to export
   * @throws PayrollException when the row limit is reached or the write fails
   */
  @Override
  public void export(Payslip payslip) {
    Objects.requireNonNull(payslip, "payslip");
    if (rows >= maxRows) {
      throw new PayrollException(
          "export_overflow", "the Parquet export reached its row limit of " + maxRows);
    }
    GenericRecord row = new GenericData.Record(ROW_SCHEMA);
    row.put("employee_id", payslip.employeeId());
    row.put("period", payslip.period().yearMonth());
    row.put("gross", payslip.gross().amount().toPlainString());
    row.put("deductions", payslip.totalDeductions().amount().toPlainString());
    row.put("net", payslip.net().amount().toPlainString());
    try {
      writer.write(row);
    } catch (IOException e) {
      throw new PayrollException("export_failed", "cannot write a Parquet row: " + e.getMessage());
    }
    rows++;
  }

  /**
   * Closes the Parquet file.
   *
   * @throws PayrollException when the file cannot be closed
   */
  @Override
  public void close() {
    try {
      writer.close();
    } catch (IOException e) {
      throw new PayrollException(
          "export_failed", "cannot close the Parquet export file: " + e.getMessage());
    }
  }
}
