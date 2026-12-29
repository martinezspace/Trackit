package com.trackit.investmentservice.bonds;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Ministry of Finance's spreadsheet of savings bonds: a sheet for each kind, a row for each series. The rates are in
 * one column per period, under a heading that only the first of them has. A period that hasn't begun is empty.
 * Headings are formulas that take their text from a dictionary in Polish and English, so they're known by its names.
 */
final class BondFile {

    private static final int RATE_SCALE = 6;

    private BondFile() {
    }

    //Fails when a sheet or a column isn't there, so that a changed file is noticed instead of read wrong
    static Collection<BondSeries> read(InputStream file) throws IOException {
        Map<String, BondSeries> series = new LinkedHashMap<>();
        try (Workbook workbook = new HSSFWorkbook(file)) {
            for (BondKind kind : BondKind.values()) {
                Sheet sheet = workbook.getSheet(kind.name());
                if (sheet == null) throw new IOException("No sheet " + kind);
                readSheet(sheet, kind).forEach(each -> series.put(each.series(), each));
            }
        }
        return series.values();
    }

    private static List<BondSeries> readSheet(Sheet sheet, BondKind kind) throws IOException {
        Row header = sheet.getRow(sheet.getFirstRowNum());
        int code = column(header, "Seria");
        int isin = column(header, "ISIN");
        int exchange = column(header, "switch_price");
        int rates = column(header, "Oprocentowanie");
        int interest = column(header, "Odsetki");
        int margin = kind.basedOn() == BondKind.BasedOn.FIXED ? -1 : column(header, "Marża");

        List<BondSeries> found = new ArrayList<>();
        for (Row row : sheet) {
            String series = text(row.getCell(code));
            if (series == null || BondKind.of(series).orElse(null) != kind) continue;

            List<BigDecimal> known = new ArrayList<>();
            for (int column = rates; column < interest && number(row.getCell(column)) != null; column++) {
                known.add(rate(row.getCell(column)));
            }
            found.add(new BondSeries(series, isin(row.getCell(isin)), margin < 0 ? null : rate(row.getCell(margin)),
                    kind == BondKind.OTS ? money(row.getCell(interest)) : null, money(row.getCell(exchange)), known));
        }
        if (found.isEmpty()) throw new IOException("No series in " + kind);
        return found;
    }

    private static int column(Row header, String name) throws IOException {
        for (Cell cell : header) {
            if (cell.getCellType() == CellType.FORMULA && cell.getCellFormula().startsWith(name)) return cell.getColumnIndex();
        }
        throw new IOException("No column " + name);
    }

    private static String text(Cell cell) {
        if (cell == null || typeOf(cell) != CellType.STRING) return null;
        //Some have a non-breaking space in front
        String text = cell.getStringCellValue().replace('\u00A0', ' ').strip();
        return text.isEmpty() ? null : text;
    }

    //Nothing is worked out from it, so a mistake in one mustn't stop the rates
    private static String isin(Cell cell) {
        String text = text(cell);
        return text != null && text.matches("[A-Z]{2}[A-Z0-9]{10}") ? text : null;
    }

    private static BigDecimal rate(Cell cell) {
        BigDecimal number = number(cell);
        return number == null ? null : number.setScale(RATE_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(Cell cell) {
        BigDecimal number = number(cell);
        return number == null ? null : number.setScale(2, RoundingMode.HALF_UP);
    }

    //Null when it's empty or a dash
    private static BigDecimal number(Cell cell) {
        return cell == null || typeOf(cell) != CellType.NUMERIC ? null : BigDecimal.valueOf(cell.getNumericCellValue());
    }

    //Some rates are formulas too, such as the margin and the inflation added up
    private static CellType typeOf(Cell cell) {
        return cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
    }
}
