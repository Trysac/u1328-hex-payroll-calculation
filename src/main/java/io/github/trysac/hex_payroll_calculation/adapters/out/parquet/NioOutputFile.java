package io.github.trysac.hex_payroll_calculation.adapters.out.parquet;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.apache.parquet.io.OutputFile;
import org.apache.parquet.io.PositionOutputStream;

/**
 * A plain NIO {@link OutputFile} for local files.
 *
 * <p>It exists so the exporter never goes through the Hadoop {@code FileSystem} layer, whose static
 * initializer refuses to run on Windows without {@code HADOOP_HOME} and {@code winutils.exe}. The
 * Parquet writer only needs the {@link OutputFile} contract, which this class fulfils with {@link
 * java.nio.file.Files#newOutputStream}.
 */
final class NioOutputFile implements OutputFile {

  private final Path file;

  NioOutputFile(Path file) {
    this.file = file;
  }

  @Override
  public PositionOutputStream create(long blockSizeHint) throws IOException {
    return new StreamOutput(
        Files.newOutputStream(
            file,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE));
  }

  @Override
  public PositionOutputStream createOrOverwrite(long blockSizeHint) throws IOException {
    return create(blockSizeHint);
  }

  @Override
  public boolean supportsBlockSize() {
    return false;
  }

  @Override
  public long defaultBlockSize() {
    return 0;
  }

  /** An output stream that reports how many bytes it has written. */
  private static final class StreamOutput extends PositionOutputStream {

    private final OutputStream delegate;
    private long pos;

    StreamOutput(OutputStream delegate) {
      this.delegate = delegate;
    }

    @Override
    public long getPos() {
      return pos;
    }

    @Override
    public void write(int b) throws IOException {
      delegate.write(b);
      pos++;
    }

    @Override
    public void write(byte[] b, int off, int len) throws IOException {
      delegate.write(b, off, len);
      pos += len;
    }

    @Override
    public void flush() throws IOException {
      delegate.flush();
    }

    @Override
    public void close() throws IOException {
      delegate.close();
    }
  }
}
