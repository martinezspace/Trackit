package com.trackit.investmentservice.csv;

import java.util.Optional;
import org.apache.poi.ss.usermodel.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

//Reads a sheet by column name, wherever the header row is
//Brokers put their own details above the table and change the column order between exports
class ExcelTable {

    private final Sheet sheet;
    private final int headerRow;
    private final Map<String, Integer> columns;

    private ExcelTable(Sheet sheet, int headerRow, Map<String, Integer> columns) {
        this.sheet = sheet;
        this.headerRow = headerRow;
        this.columns = columns;
    }

    static ExcelTable find(Sheet sheet, String... requiredColumns) {
        return findOptional(sheet, requiredColumns).orElseThrow(() -> new FileFormatException(
                "Couldn't find a table with the columns " + String.join(", ", requiredColumns)));
    }

    //For sheets that not every export has
    static Optional<ExcelTable> findOptional(Sheet sheet, String... requiredColumns) {
        if (sheet == null) return Optional.empty();
        List<String> required = Arrays.asList(requiredColumns);
        for (Row row : sheet) {
            Map<String, Integer> columns = new HashMap<>();
            for (Cell cell : row) {
                if (cell.getCellType() == CellType.STRING) {
                    columns.putIfAbsent(cell.getStringCellValue().trim(), cell.getColumnIndex());
                }
            }
            if (columns.keySet().containsAll(required)) {
                return Optional.of(new ExcelTable(sheet, row.getRowNum(), columns));
            }
        }
        return Optional.empty();
    }

    void forEachRow(Consumer<TableRow> action) {
        rows().forEach(action);
    }

    List<TableRow> rows() {
        List<TableRow> rows = new ArrayList<>();
        for (int i = headerRow + 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row != null && !isEmpty(row)) {
                rows.add(new TableRow(row));
            }
        }
        return rows;
    }

    private static boolean isEmpty(Row row) {
        for (Cell cell : row) {
            if (cell.getCellType() == CellType.STRING ? !cell.getStringCellValue().isBlank()
                    : cell.getCellType() != CellType.BLANK) {
                return false;
            }
        }
        return true;
    }

    class TableRow {
        private final Row row;

        private TableRow(Row row) {
            this.row = row;
        }

        //As shown in a spreadsheet
        int number() {
            return row.getRowNum() + 1;
        }

        //Empty when the column or the value is missing
        String text(String column) {
            Cell cell = cell(column);
            if (cell == null) return "";
            return switch (cell.getCellType()) {
                case STRING -> cell.getStringCellValue().trim();
                case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                        ? cell.getLocalDateTimeCellValue().toString()
                        : plain(BigDecimal.valueOf(cell.getNumericCellValue()));
                default -> "";
            };
        }

        //Null when empty, fails the row when it isn't a number
        BigDecimal decimal(String column) {
            Cell cell = cell(column);
            if (cell != null && cell.getCellType() == CellType.NUMERIC) {
                return BigDecimal.valueOf(cell.getNumericCellValue());
            }
            String text = text(column).replaceAll("[\\s\\u00a0]", "").replace(',', '.');
            if (text.isEmpty()) return null;
            try {
                return new BigDecimal(text);
            } catch (NumberFormatException e) {
                throw RowException.failed("'" + column + "' isn't a number");
            }
        }

        BigDecimal requiredDecimal(String column) {
            BigDecimal value = decimal(column);
            if (value == null) throw RowException.failed("'" + column + "' is empty");
            return value;
        }

        LocalDateTime dateTime(String column) {
            Cell cell = cell(column);
            if (cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue();
            }
            String text = text(column);
            try {
                return text.length() > 10
                        ? LocalDateTime.parse(text.replace(' ', 'T'))
                        : LocalDate.parse(text).atStartOfDay();
            } catch (DateTimeParseException e) {
                throw RowException.failed("'" + column + "' isn't a date");
            }
        }

        private Cell cell(String column) {
            Integer index = columns.get(column);
            return index == null ? null : row.getCell(index);
        }
    }

    static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
