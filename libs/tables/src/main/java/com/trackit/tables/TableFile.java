package com.trackit.tables;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A CSV or Excel file as rows of cells, before anyone knows what they mean.
 *
 * @param sheets one for each sheet of an Excel file, and one without a name for a CSV
 */
public record TableFile(List<TableSheet> sheets) {

    /** @param rows without the empty ones */
    public record TableSheet(String name, List<Row> rows) {
    }

    static final String UNREADABLE = "This file can't be read as CSV or Excel";
    static final String TOO_LONG = "This file has more than 50,000 rows. Export a shorter period.";

    private static final int MOST_ROWS = 50_000;
    private static final int MOST_COLUMNS = 100;
    private static final char[] DELIMITERS = {';', ',', '\t', '|'};

    /** What the file is gets decided by its first bytes, because names can be wrong. */
    public static TableFile read(byte[] file) {
        boolean excel = file.length > 4 && (file[0] == 'P' && file[1] == 'K' || (file[0] & 0xff) == 0xD0 && (file[1] & 0xff) == 0xCF);
        List<TableSheet> sheets = excel ? excel(file) : List.of(new TableSheet("", csv(decode(file))));
        List<TableSheet> filled = sheets.stream().filter(sheet -> !sheet.rows().isEmpty()).toList();
        if (filled.isEmpty()) throw new TableException("The file is empty");
        return new TableFile(filled);
    }

    private static List<TableSheet> excel(byte[] file) {
        List<TableSheet> sheets = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(file))) {
            for (Sheet sheet : workbook) {
                List<Row> rows = new ArrayList<>();
                for (org.apache.poi.ss.usermodel.Row each : sheet) {
                    List<Cell> cells = new ArrayList<>();
                    for (int i = 0; i < Math.min(each.getLastCellNum(), MOST_COLUMNS); i++) cells.add(cell(each.getCell(i)));
                    add(rows, new Row(each.getRowNum() + 1, cells));
                }
                sheets.add(new TableSheet(sheet.getSheetName(), rows));
            }
        } catch (TableException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            //POI has a kind of exception for each way a file can be broken or locked with a password
            throw new TableException(UNREADABLE);
        }
        return sheets;
    }

    private static Cell cell(org.apache.poi.ss.usermodel.Cell cell) {
        if (cell == null) return Cell.EMPTY;
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> Cell.of(cell.getStringCellValue());
            case BOOLEAN -> Cell.of(String.valueOf(cell.getBooleanCellValue()));
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    LocalDateTime time = cell.getLocalDateTimeCellValue();
                    String text = time.toLocalTime().equals(LocalTime.MIDNIGHT) ? time.toLocalDate().toString()
                            : time.toString().replace('T', ' ');
                    yield new Cell(text, null, time);
                }
                BigDecimal number = BigDecimal.valueOf(cell.getNumericCellValue());
                yield new Cell(number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString(), number, null);
            }
            default -> Cell.EMPTY;
        };
    }

    private static List<Row> csv(String text) {
        if (text.indexOf('\0') >= 0) throw new TableException(UNREADABLE);
        //Empty lines count, so that a row's number is the one a spreadsheet shows. Quotes in names aren't always escaped.
        CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(delimiter(text)).setIgnoreEmptyLines(false)
                .setTrailingData(true).setLenientEof(true).get();
        List<Row> rows = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            for (CSVRecord each : parser) {
                add(rows, new Row((int) each.getRecordNumber(), each.stream().limit(MOST_COLUMNS).map(Cell::of).toList()));
            }
        } catch (IOException | UncheckedIOException | IllegalStateException e) {
            throw new TableException(UNREADABLE);
        }
        return rows;
    }

    private static void add(List<Row> rows, Row row) {
        if (row.isEmpty()) return;
        if (rows.size() == MOST_ROWS) throw new TableException(TOO_LONG);
        rows.add(row);
    }

    //The one that splits the most lines into equally many cells. A bank's own details above the table have fewer.
    private static char delimiter(String text) {
        List<String> lines = text.lines().filter(line -> !line.isBlank()).limit(60).toList();
        char best = ',';
        long most = 0;
        for (char each : DELIMITERS) {
            Map<Long, Long> counts = new HashMap<>();
            lines.forEach(line -> counts.merge(outsideQuotes(line, each), 1L, Long::sum));
            long score = counts.entrySet().stream().filter(count -> count.getKey() > 0)
                    .mapToLong(count -> count.getValue() * 100 + count.getKey()).max().orElse(0);
            if (score > most) {
                most = score;
                best = each;
            }
        }
        return best;
    }

    private static long outsideQuotes(String line, char delimiter) {
        long count = 0;
        boolean quoted = false;
        for (char each : line.toCharArray()) {
            if (each == '"') quoted = !quoted;
            else if (each == delimiter && !quoted) count++;
        }
        return count;
    }

    //Polish banks write either UTF-8 or the older Windows encoding, and never say which
    private static String decode(byte[] file) {
        if (file.length > 1 && (file[0] & 0xff) == 0xFF && (file[1] & 0xff) == 0xFE) return withoutMark(new String(file, StandardCharsets.UTF_16LE));
        if (file.length > 1 && (file[0] & 0xff) == 0xFE && (file[1] & 0xff) == 0xFF) return withoutMark(new String(file, StandardCharsets.UTF_16BE));
        try {
            return withoutMark(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString());
        } catch (CharacterCodingException e) {
            return new String(file, Charset.forName("windows-1250"));
        }
    }

    private static String withoutMark(String text) {
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }
}
