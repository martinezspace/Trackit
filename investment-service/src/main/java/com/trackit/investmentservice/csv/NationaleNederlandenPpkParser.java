package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class NationaleNederlandenPpkParser implements CsvParser {

    private static final String DATE = "Data zlecenia";
    private static final String VALUATION_DATE = "Data wyceny";
    private static final String TYPE = "Typ transakcji";
    private static final String PERIOD = "Okres składki";
    private static final String AMOUNT = "Kwota (PLN)";
    private static final String FUND_NAME = "Nazwa funduszu";
    private static final String UNIT_PRICE = "Cena jednostki (PLN)";
    private static final String UNITS = "Liczba jednostek";
    private static final String TAX = "Podatek (PLN)";

    @Override
    public ParsedFile parse(InputStream fileStream) {
        try (Workbook workbook = WorkbookFactory.create(fileStream)) {
            ParsedFile file = new ParsedFile();
            ExcelTable.find(workbook.getSheetAt(0), DATE, TYPE, AMOUNT, FUND_NAME, UNIT_PRICE, UNITS)
                    .forEachRow(row -> file.addRow(row.number(), () -> parseRow(row, file)));
            return file;
        } catch (FileFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new FileFormatException("This file isn't a valid Excel file", e);
        }
    }

    private ParsedTransaction parseRow(ExcelTable.TableRow row, ParsedFile file) {
        TransactionType type = toType(row.text(TYPE));
        String fundName = row.text(FUND_NAME);
        if (fundName.isEmpty()) throw RowException.failed("The fund's name is empty");

        LocalDate date = row.dateTime(DATE).toLocalDate();
        BigDecimal amount = row.requiredDecimal(AMOUNT);
        BigDecimal unitPrice = row.requiredDecimal(UNIT_PRICE);
        BigDecimal units = row.requiredDecimal(UNITS);
        if (unitPrice.signum() == 0 || units.signum() == 0) {
            throw RowException.failed("The unit price or number of units is zero");
        }
        BigDecimal tax = row.decimal(TAX);
        boolean taxed = tax != null && tax.signum() != 0;

        //The file has no IDs. Every identifying column counts, because the same amount
        //can be paid by the employee and the employer, or into two funds, on one day.
        String externalId = file.buildId(date, dateOnly(row.text(VALUATION_DATE)), row.text(TYPE), row.text(PERIOD),
                fundName, ExcelTable.plain(amount), ExcelTable.plain(unitPrice), ExcelTable.plain(units));

        return ParsedTransaction.builder()
                .externalId(externalId)
                .transactionType(type)
                .transactionDate(date)
                .instrumentName(fundName) //PPK funds have no ISIN and no ticker
                .quantity(units.abs())
                .price(unitPrice)
                .priceCurrency("PLN")
                .amount(amount.abs())
                .currency("PLN")
                .tax(taxed ? tax.abs() : null)
                .taxCurrency(taxed ? "PLN" : null)
                .build();
    }

    //The same day reads differently depending on whether Excel stored it as text or as a date
    private String dateOnly(String value) {
        return value.substring(0, Math.min(10, value.length()));
    }

    private TransactionType toType(String type) {
        return switch (type) {
            case "Wpłata podstawowa pracownika",
                 "Wpłata podstawowa pracodawcy",
                 "Dopłata roczna od państwa",
                 "Wpłata dodatkowa pracownika",
                 "Wpłata powitalna" -> TransactionType.BUY;
            case "Wypłata", "Zwrot" -> TransactionType.SELL;
            default -> throw RowException.skipped("'" + type + "' isn't supported yet");
        };
    }
}
