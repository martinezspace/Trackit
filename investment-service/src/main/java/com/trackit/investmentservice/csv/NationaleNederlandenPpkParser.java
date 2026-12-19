package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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
    private static final String UNITS_VALUE = "Wartość jednostek (PLN)";
    private static final String TAX = "Podatek (PLN)";

    @Override
    public ParsedFile parse(InputStream fileStream) {
        try (Workbook workbook = WorkbookFactory.create(fileStream)) {
            ParsedFile file = new ParsedFile();
            List<ExcelTable.TableRow> rows = ExcelTable
                    .find(workbook.getSheetAt(0), DATE, TYPE, AMOUNT, FUND_NAME, UNIT_PRICE, UNITS).rows();
            ExcelTable.TableRow payment = null;
            for (int i = 0; i < rows.size(); i++) {
                ExcelTable.TableRow row = rows.get(i);
                if (payment == null || !continuesPayment(row)) payment = row;
                boolean split = row != payment || i + 1 < rows.size() && continuesPayment(rows.get(i + 1));
                ExcelTable.TableRow currentPayment = payment;
                file.addRow(row.number(), () -> parseRow(row, currentPayment, split, file));
            }
            return file;
        } catch (FileFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new FileFormatException("This file isn't a valid Excel file", e);
        }
    }

    //A payment into two funds has a second row, with only the fund filled in
    private boolean continuesPayment(ExcelTable.TableRow row) {
        return row.text(TYPE).isEmpty() && row.text(DATE).isEmpty() && !row.text(FUND_NAME).isEmpty();
    }

    //payment is the row itself, or the one above it that has the date and type
    private ParsedTransaction parseRow(ExcelTable.TableRow row, ExcelTable.TableRow payment, boolean split,
                                       ParsedFile file) {
        TransactionType type = toType(payment.text(TYPE));
        String fundName = row.text(FUND_NAME);
        if (fundName.isEmpty()) throw RowException.failed("The fund's name is empty");

        LocalDate date = payment.dateTime(DATE).toLocalDate();
        //A split payment only gives the total, so each fund counts for the value of its units
        BigDecimal amount = split ? row.requiredDecimal(UNITS_VALUE) : row.requiredDecimal(AMOUNT);
        BigDecimal unitPrice = row.requiredDecimal(UNIT_PRICE);
        BigDecimal units = row.requiredDecimal(UNITS);
        if (unitPrice.signum() == 0 || units.signum() == 0) {
            throw RowException.failed("The unit price or number of units is zero");
        }
        BigDecimal tax = row.decimal(TAX);
        boolean taxed = tax != null && tax.signum() != 0;

        //The file has no IDs. Every identifying column counts, because the same amount
        //can be paid by the employee and the employer, or into two funds, on one day.
        String externalId = file.buildId(date, dateOnly(payment.text(VALUATION_DATE)), payment.text(TYPE), payment.text(PERIOD),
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
                 "Wpłata powitalna",
                 "Wpłata powitalna od państwa" -> TransactionType.BUY;
            case "Wypłata", "Zwrot" -> TransactionType.SELL;
            //Moving money between the funds of the account
            case "Konwersja" -> throw RowException.skipped("'" + type + "' isn't supported yet");
            default -> throw RowException.unknown(type);
        };
    }
}
