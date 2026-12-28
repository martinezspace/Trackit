package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DEGIRO's account statement (Account.csv), which has everything that moved money: a trade, its fee and the currency
 * changed for it are rows of their own. The header and the descriptions follow the user's language, so columns are
 * known by their place, and rows by words. Polish and English are complete, other languages have what is known.
 * date, time, value date, product, ISIN, description, rate, currency, amount, balance's currency, balance, order
 */
@Component
public class DegiroParser implements CsvParser {

    private static final int DATE = 0;
    private static final int TIME = 1;
    private static final int PRODUCT = 3;
    private static final int ISIN = 4;
    private static final int DESCRIPTION = 5;
    private static final int CURRENCY = 7;
    private static final int AMOUNT = 8;

    //Local time already
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final String BUY = "kupno|zakup|buy|koop|kauf|achat|compra";
    private static final String SELL = "sprzedaż|sell|verkoop|verkauf|vente|venta|venda";
    //"Kupno 4 11 Bit Studios SA@451 PLN (PL11BTS00015)", "Koop 1 @ 33,9 USD"
    private static final Pattern TRADE = pattern("^(?:(" + BUY + ")|" + SELL + ") ([\\d.,]+)(?: .*)?@ *([\\d.,\\s\\u00a0]*\\d) *([A-Z]{3})\\b");
    //"FUZJA: Sprzedaż 120 ...", "STOCK DIVIDEND: Koop 999 @ 0 EUR"
    private static final Pattern COMPANY_CHANGE = pattern("^[^:]{3,40}: *(?:" + BUY + "|" + SELL + ") |^(?:fuzja|merger|split|spin-?off|delisting)\\b");
    //Between the user's two pockets at DEGIRO, or into its money market fund, or only held for a while
    private static final Pattern OWN_MOVE = pattern("cash sweep|processed flatex|reservation|rezerwacja|cash account at flatex"
            + "|geldrekening bij flatex|konta gotówkowego we flatex|fundusz\\S* gotówkow|money market|cash fund|geldmarkt|fonds monétaire");
    private static final Pattern CONVERSION = pattern("^fx |^valuta (?:creditering|debitering)|wymiana walut|divisa$|währungswechsel|opération de change");
    private static final Pattern DIVIDEND = pattern("dywidend|dividend");
    private static final Pattern TAX = pattern("podatek|tax|belasting|steuer|impôt|impuesto|retención|imposto");
    private static final Pattern DEPOSIT = pattern("depozyt|wpłata|deposit|storting|einzahlung|versement|dépôt|^ingreso$|depósito");
    private static final Pattern WITHDRAWAL = pattern("wypłata|withdrawal|terugstorting|auszahlung|retrait|^retirada$");
    private static final Pattern INTEREST = pattern("odsetki|interest|rente|zinsen|intérêt|interés|juros");
    private static final Pattern FEE = pattern("opłat|\\bfees?\\b|kosten|gebühr|frais|comisi|comiss|stamp duty|podatek od transakcji|transaction tax|transactiebelasting");

    private static Pattern pattern(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private enum Kind { TRADE, COMPANY_CHANGE, OWN_MOVE, CONVERSION, DIVIDEND, TAX, DEPOSIT_OR_WITHDRAWAL, INTEREST, FEE, UNKNOWN }

    private record Row(int number, CSVRecord cells, String description, Kind kind) {
        String isin() {
            String isin = CsvFile.cell(cells, ISIN);
            return isin.matches("[A-Z]{2}[A-Z0-9]{9}\\d") ? isin : null;
        }

        BigDecimal amount() {
            String amount = CsvFile.cell(cells, AMOUNT);
            return amount.isEmpty() ? BigDecimal.ZERO : LocalNumbers.money(amount);
        }
    }

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<CSVRecord> records = CsvFile.read(fileStream);
        CSVRecord header = records.isEmpty() ? null : records.getFirst();
        if (header != null && header.size() > 12 && header.get(ISIN - 1).equalsIgnoreCase("ISIN")) {
            throw new FileFormatException("This is DEGIRO's list of transactions. Import the account statement (Account.csv) "
                    + "instead, which has the trades and the money too");
        }
        if (header == null || header.size() < 11 || !header.get(ISIN).equalsIgnoreCase("ISIN")) {
            throw new FileFormatException("This doesn't look like an account statement from DEGIRO");
        }

        List<Row> rows = rows(records);
        Set<Integer> takenBack = takenBack(rows);
        ParsedFile file = new ParsedFile();
        for (Row row : rows) {
            file.addRow(row.number(), () -> {
                if (takenBack.contains(row.number())) throw RowException.skipped(TakenBack.REASON);
                return parseRow(row, file);
            });
        }
        return file;
    }

    //A long description or order number goes on in the next row, which has nothing else
    private static List<Row> rows(List<CSVRecord> records) {
        List<Row> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            CSVRecord cells = records.get(i);
            if (CsvFile.isEmpty(cells)) continue;
            String description = CsvFile.cell(cells, DESCRIPTION).replace('\n', ' ');
            boolean goesOn = CsvFile.cell(cells, DATE).isEmpty() && CsvFile.cell(cells, AMOUNT).isEmpty();
            if (goesOn && !rows.isEmpty()) {
                if (description.isEmpty()) continue;
                Row before = rows.removeLast();
                String whole = before.description() + " " + description;
                rows.add(new Row(before.number(), before.cells(), whole, kindOf(whole, before.cells())));
                continue;
            }
            rows.add(new Row(i + 1, cells, description, kindOf(description, cells)));
        }
        return rows;
    }

    private static Kind kindOf(String description, CSVRecord cells) {
        if (OWN_MOVE.matcher(description).find() || CsvFile.cell(cells, ISIN).equals("NLFLATEXACNT")) return Kind.OWN_MOVE;
        if (TRADE.matcher(description).find()) return Kind.TRADE;
        if (COMPANY_CHANGE.matcher(description).find()) return Kind.COMPANY_CHANGE;
        if (CONVERSION.matcher(description).find()) return Kind.CONVERSION;
        //"Dividend" can be in a fee's name too, but never without its own word
        if (FEE.matcher(description).find()) return Kind.FEE;
        if (DIVIDEND.matcher(description).find()) return TAX.matcher(description).find() ? Kind.TAX : Kind.DIVIDEND;
        if (INTEREST.matcher(description).find()) return Kind.INTEREST;
        if (DEPOSIT.matcher(description).find() || WITHDRAWAL.matcher(description).find()) return Kind.DEPOSIT_OR_WITHDRAWAL;
        return Kind.UNKNOWN;
    }

    private static Set<Integer> takenBack(List<Row> rows) {
        List<TakenBack.Entry> entries = new ArrayList<>();
        for (Row row : rows) {
            if (row.kind() != Kind.DIVIDEND && row.kind() != Kind.TAX && row.kind() != Kind.FEE) continue;
            try {
                entries.add(new TakenBack.Entry(row.number(), String.join("|", row.kind().name(), CsvFile.cell(row.cells(), ISIN),
                        CsvFile.cell(row.cells(), CURRENCY)), row.amount()));
            } catch (RowException e) {
                //It's reported when the row itself is read
            }
        }
        return TakenBack.rows(entries);
    }

    private ParsedTransaction parseRow(Row row, ParsedFile file) {
        if (row.kind() == Kind.OWN_MOVE) throw RowException.skipped("Moves inside the same account don't change it");
        if (row.kind() == Kind.COMPANY_CHANGE) throw RowException.skipped(CompanyChange.REASON);
        BigDecimal amount = row.amount();
        if (row.kind() != Kind.TRADE && amount.signum() == 0) throw RowException.skipped("No money moved, so it changes nothing");
        String currency = CsvFile.cell(row.cells(), CURRENCY);
        if (currency.length() != 3) throw RowException.failed("The row has no currency");
        boolean out = amount.signum() < 0;

        TransactionType type = switch (row.kind()) {
            case TRADE -> null;
            case CONVERSION -> out ? TransactionType.CONVERSION_OUT : TransactionType.CONVERSION_IN;
            case DIVIDEND -> usually(!out, TransactionType.DIVIDEND);
            case TAX -> usually(out, TransactionType.TAX);
            case FEE -> usually(out, TransactionType.FEE);
            //What the user pays for borrowed money is a cost
            case INTEREST -> out ? TransactionType.FEE : TransactionType.INTEREST;
            case DEPOSIT_OR_WITHDRAWAL -> out ? TransactionType.WITHDRAWAL : TransactionType.DEPOSIT;
            //The description can hold an amount or a name, so it isn't repeated
            default -> throw RowException.unknown();
        };
        LocalDate date;
        LocalTime time;
        try {
            date = LocalDate.parse(CsvFile.cell(row.cells(), DATE), DAY);
            String at = CsvFile.cell(row.cells(), TIME);
            time = at.isEmpty() ? null : LocalTime.parse(at);
        } catch (DateTimeParseException e) {
            throw RowException.failed("The time isn't a date");
        }
        //A currency's rows name the share it was changed for, which isn't what they are about
        String isin = row.kind() == Kind.CONVERSION ? null : row.isin();
        String product = CsvFile.cell(row.cells(), PRODUCT);
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                .externalId(file.buildId(date, time, CsvFile.cell(row.cells(), ISIN), row.description(),
                        CsvFile.cell(row.cells(), AMOUNT), currency))
                .transactionType(type)
                .transactionDate(date)
                .transactionTime(time)
                .isin(isin)
                .instrumentName(isin == null || product.isEmpty() ? null : product)
                .amount(amount.abs())
                .currency(currency);
        return row.kind() == Kind.TRADE ? trade(transaction, row, amount, isin) : transaction.build();
    }

    private static ParsedTransaction trade(ParsedTransaction.ParsedTransactionBuilder transaction, Row row, BigDecimal amount,
                                           String isin) {
        Matcher trade = TRADE.matcher(row.description());
        if (!trade.find()) throw RowException.unknown();
        if (isin == null) throw RowException.failed("The trade has no ISIN");
        boolean buy = trade.group(1) != null;
        if (amount.signum() == (buy ? 1 : -1)) throw RowException.skipped("Corrections aren't supported yet");
        String currency = trade.group(4).toUpperCase(Locale.ROOT);
        boolean inPence = currency.equals("GBX");
        LocalNumbers.Trade read = LocalNumbers.trade(trade.group(2), trade.group(3), inPence, amount);
        return transaction.transactionType(buy ? TransactionType.BUY : TransactionType.SELL)
                .quantity(read.quantity())
                .price(read.price())
                .priceCurrency(inPence ? "GBP" : currency)
                .build();
    }

    private static TransactionType usually(boolean asUsual, TransactionType type) {
        if (!asUsual) throw RowException.skipped("Corrections aren't supported yet");
        return type;
    }
}
