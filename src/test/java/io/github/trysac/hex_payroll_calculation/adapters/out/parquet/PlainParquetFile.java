package io.github.trysac.hex_payroll_calculation.adapters.out.parquet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal reader for the Parquet files this project writes, used by the tests.
 *
 * <p>The dependency set of this library has no hadoop-mapreduce-client-core, so the Parquet readers
 * of parquet-hadoop cannot even be class-loaded. This reader parses the file footer and the plain,
 * uncompressed data pages directly, which is enough to read back the payslip rows written by {@link
 * ParquetPayslipExporter}.
 */
public final class PlainParquetFile {

  private static final byte[] MAGIC = {'P', 'A', 'R', '1'};
  private static final int PAGE_TYPE_DATA = 0;
  private static final int PAGE_TYPE_DATA_V2 = 3;

  private final List<String> columns;
  private final long numRows;
  private final List<Map<String, String>> rows;

  private PlainParquetFile(List<String> columns, long numRows, List<Map<String, String>> rows) {
    this.columns = columns;
    this.numRows = numRows;
    this.rows = rows;
  }

  /**
   * Returns the leaf column names of the file, in schema order.
   *
   * @return the column names
   */
  public List<String> columns() {
    return columns;
  }

  /**
   * Returns the number of rows recorded in the file footer.
   *
   * @return the number of rows
   */
  public long numRows() {
    return numRows;
  }

  /**
   * Returns every row of the file as a column-name to value map.
   *
   * @return the rows, in file order
   */
  public List<Map<String, String>> rows() {
    return rows;
  }

  /**
   * Reads a Parquet file written with plain, uncompressed pages.
   *
   * @param file the Parquet file
   * @return the parsed file
   * @throws IOException when the file is not a readable Parquet file
   */
  public static PlainParquetFile read(Path file) throws IOException {
    byte[] data = Files.readAllBytes(file);
    if (data.length < 12) {
      throw new IOException("not a Parquet file: " + file);
    }
    for (int i = 0; i < 4; i++) {
      if (data[i] != MAGIC[i] || data[data.length - 4 + i] != MAGIC[i]) {
        throw new IOException("not a Parquet file: " + file);
      }
    }
    int footerLength = readIntLE(data, data.length - 8);
    int footerOffset = data.length - 8 - footerLength;
    Thrift t = new Thrift(data, footerOffset, footerLength);
    List<String> columns = new ArrayList<>();
    long numRows = 0;
    List<List<Chunk>> groups = new ArrayList<>();
    int field;
    while ((field = t.nextField()) != 0) {
      switch (field) {
        case 2 -> columns.addAll(readSchema(t));
        case 3 -> numRows = t.readI64();
        case 4 -> {
          int[] header = t.listHeader();
          for (int i = 0; i < header[0]; i++) {
            groups.add(readRowGroup(t));
          }
        }
        default -> t.skip(t.type);
      }
    }
    List<Map<String, String>> rows = new ArrayList<>();
    for (List<Chunk> group : groups) {
      rows.addAll(readRows(data, group));
    }
    return new PlainParquetFile(columns, numRows, rows);
  }

  private static List<String> readSchema(Thrift t) throws IOException {
    int[] header = t.listHeader();
    List<String> names = new ArrayList<>();
    for (int i = 0; i < header[0]; i++) {
      String name = null;
      boolean leaf = true;
      int saved = t.beginStruct();
      int field;
      while ((field = t.nextField()) != 0) {
        if (field == 4) {
          name = t.readBinary();
        } else if (field == 5) {
          leaf = false;
          t.readI64();
        } else {
          t.skip(t.type);
        }
      }
      t.endStruct(saved);
      if (leaf && name != null) {
        names.add(name);
      }
    }
    return names;
  }

  private static List<Chunk> readRowGroup(Thrift t) throws IOException {
    List<Chunk> chunks = new ArrayList<>();
    int saved = t.beginStruct();
    int field;
    while ((field = t.nextField()) != 0) {
      if (field == 1) {
        int[] header = t.listHeader();
        for (int i = 0; i < header[0]; i++) {
          chunks.add(readColumnChunk(t));
        }
      } else {
        t.skip(t.type);
      }
    }
    t.endStruct(saved);
    return chunks;
  }

  private static Chunk readColumnChunk(Thrift t) throws IOException {
    Chunk chunk = null;
    int saved = t.beginStruct();
    int field;
    while ((field = t.nextField()) != 0) {
      if (field == 3) {
        chunk = readColumnMetaData(t);
      } else {
        t.skip(t.type);
      }
    }
    t.endStruct(saved);
    if (chunk == null) {
      throw new IOException("a column chunk has no metadata");
    }
    return chunk;
  }

  private static Chunk readColumnMetaData(Thrift t) throws IOException {
    String name = null;
    long dataPageOffset = 0;
    long dictionaryPageOffset = 0;
    long totalCompressedSize = 0;
    int saved = t.beginStruct();
    int field;
    while ((field = t.nextField()) != 0) {
      switch (field) {
        case 3 -> {
          int[] header = t.listHeader();
          for (int i = 0; i < header[0]; i++) {
            name = t.readBinary();
          }
        }
        case 7 -> totalCompressedSize = t.readI64();
        case 9 -> dataPageOffset = t.readI64();
        case 11 -> dictionaryPageOffset = t.readI64();
        default -> t.skip(t.type);
      }
    }
    t.endStruct(saved);
    if (name == null) {
      throw new IOException("a column chunk has no name");
    }
    return new Chunk(name, dataPageOffset, dictionaryPageOffset, totalCompressedSize);
  }

  private static List<Map<String, String>> readRows(byte[] data, List<Chunk> group)
      throws IOException {
    List<List<String>> values = new ArrayList<>();
    for (Chunk chunk : group) {
      values.add(readColumnValues(data, chunk));
    }
    int rows = values.isEmpty() ? 0 : values.get(0).size();
    List<Map<String, String>> result = new ArrayList<>();
    for (int i = 0; i < rows; i++) {
      Map<String, String> row = new LinkedHashMap<>();
      for (int c = 0; c < group.size(); c++) {
        row.put(group.get(c).name(), values.get(c).get(i));
      }
      result.add(row);
    }
    return result;
  }

  private static List<String> readColumnValues(byte[] data, Chunk chunk) throws IOException {
    long start = chunk.dataPageOffset();
    if (chunk.dictionaryPageOffset() > 0 && chunk.dictionaryPageOffset() < start) {
      start = chunk.dictionaryPageOffset();
    }
    long end = start + chunk.totalCompressedSize();
    if (end > data.length) {
      throw new IOException("a column chunk points outside the Parquet file");
    }
    List<String> values = new ArrayList<>();
    long offset = start;
    while (offset < end) {
      int pageStart = (int) offset;
      Thrift p = new Thrift(data, pageStart, (int) (end - offset));
      int pageType = -1;
      int compressedSize = 0;
      int numValues = 0;
      int definitionLevels = 0;
      int repetitionLevels = 0;
      int saved = p.beginStruct();
      int field;
      while ((field = p.nextField()) != 0) {
        switch (field) {
          case 1 -> pageType = (int) p.readI64();
          case 3 -> compressedSize = (int) p.readI64();
          case 5 -> { // DataPageHeader
            int inner = p.beginStruct();
            int headerField;
            while ((headerField = p.nextField()) != 0) {
              if (headerField == 1) {
                numValues = (int) p.readI64();
              } else {
                p.skip(p.type);
              }
            }
            p.endStruct(inner);
          }
          case 8 -> { // DataPageHeaderV2
            int inner = p.beginStruct();
            int headerField;
            while ((headerField = p.nextField()) != 0) {
              switch (headerField) {
                case 1 -> numValues = (int) p.readI64();
                case 5 -> definitionLevels = (int) p.readI64();
                case 6 -> repetitionLevels = (int) p.readI64();
                default -> p.skip(p.type);
              }
            }
            p.endStruct(inner);
          }
          default -> p.skip(p.type);
        }
      }
      p.endStruct(saved);
      int dataStart = p.position();
      if (pageType == PAGE_TYPE_DATA || pageType == PAGE_TYPE_DATA_V2) {
        int valueStart =
            dataStart + (pageType == PAGE_TYPE_DATA_V2 ? repetitionLevels + definitionLevels : 0);
        for (int i = 0; i < numValues; i++) {
          int length = readIntLE(data, valueStart);
          valueStart += 4;
          values.add(new String(data, valueStart, length, StandardCharsets.UTF_8));
          valueStart += length;
        }
      }
      offset = (long) dataStart + compressedSize;
    }
    return values;
  }

  private static int readIntLE(byte[] data, int offset) throws IOException {
    if (offset < 0 || offset + 4 > data.length) {
      throw new IOException("truncated Parquet file");
    }
    return (data[offset] & 0xff)
        | (data[offset + 1] & 0xff) << 8
        | (data[offset + 2] & 0xff) << 16
        | (data[offset + 3] & 0xff) << 24;
  }

  /** One column chunk of a row group. */
  private record Chunk(
      String name, long dataPageOffset, long dictionaryPageOffset, long totalCompressedSize) {}

  /** A minimal thrift compact protocol reader over a byte buffer. */
  private static final class Thrift {

    private static final int STOP = 0;
    private static final int BOOLEAN_TRUE = 1;
    private static final int BOOLEAN_FALSE = 2;
    private static final int BYTE = 3;
    private static final int I16 = 4;
    private static final int I32 = 5;
    private static final int I64 = 6;
    private static final int DOUBLE = 7;
    private static final int BINARY = 8;
    private static final int LIST = 9;
    private static final int SET = 10;
    private static final int MAP = 11;
    private static final int STRUCT = 12;

    private final byte[] buf;
    private final int end;
    private int pos;
    private int lastFieldId;
    int type;

    Thrift(byte[] buf, int start, int length) {
      this.buf = buf;
      this.pos = start;
      this.end = start + length;
    }

    int position() {
      return pos;
    }

    int beginStruct() {
      int saved = lastFieldId;
      lastFieldId = 0;
      return saved;
    }

    void endStruct(int saved) {
      lastFieldId = saved;
    }

    /**
     * Returns the next field id, or 0 at the end of the struct; the type is left in {@link #type}.
     */
    int nextField() throws IOException {
      int b = readByte();
      int t = b & 0x0f;
      if (t == STOP) {
        return 0;
      }
      int id;
      if ((b & 0xf0) != 0) {
        id = lastFieldId + ((b & 0xf0) >>> 4);
      } else {
        id = (int) zigzag(varint());
      }
      lastFieldId = id;
      type = t;
      return id;
    }

    private int readByte() throws IOException {
      if (pos >= end) {
        throw new IOException("truncated Parquet metadata");
      }
      return buf[pos++] & 0xff;
    }

    long varint() throws IOException {
      long result = 0;
      int shift = 0;
      while (true) {
        int b = readByte();
        result |= (b & 0x7fL) << shift;
        if ((b & 0x80) == 0) {
          return result;
        }
        shift += 7;
        if (shift > 63) {
          throw new IOException("malformed varint in the Parquet metadata");
        }
      }
    }

    private long zigzag(long value) {
      return (value >>> 1) ^ -(value & 1);
    }

    long readI64() throws IOException {
      return zigzag(varint());
    }

    String readBinary() throws IOException {
      int length = (int) varint();
      if (pos + length > end) {
        throw new IOException("truncated Parquet metadata");
      }
      String value = new String(buf, pos, length, StandardCharsets.UTF_8);
      pos += length;
      return value;
    }

    int[] listHeader() throws IOException {
      int b = readByte();
      int size = (b & 0xf0) >>> 4;
      int t = b & 0x0f;
      if (size == 15) {
        size = (int) varint();
      }
      return new int[] {size, t};
    }

    void skip(int t) throws IOException {
      switch (t) {
        case BOOLEAN_TRUE, BOOLEAN_FALSE -> {}
        case BYTE -> pos++;
        case I16, I32, I64 -> varint();
        case DOUBLE -> pos += 8;
        case BINARY -> {
          // Read the length first: in "pos += varint()" the old pos is captured before varint()
          // moves it.
          int length = (int) varint();
          pos += length;
        }
        case LIST, SET -> {
          int[] header = listHeader();
          for (int i = 0; i < header[0]; i++) {
            skip(header[1]);
          }
        }
        case MAP -> throw new IOException("Parquet metadata maps are not supported");
        case STRUCT -> {
          int saved = beginStruct();
          while (nextField() != 0) {
            skip(type);
          }
          endStruct(saved);
        }
        default -> throw new IOException("unknown thrift type " + t);
      }
    }
  }
}
