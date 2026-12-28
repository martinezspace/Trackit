package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BOSSA gives two files, read by this one parser: the trades, "data;papier;isin;ilość;-;cena;wartość;prowizja;...",
 * and the money without them, "data;tytuł operacji;szczegóły;kwota;waluta".
 */
@Component
public class BossaParser implements CsvParser {

    private static final List<String> TRADES = List.of("data", "papier", "isin", "ilość", "-", "cena", "wartość", "prowizja", "waluta");
    private static final List<String> MONEY = List.of("data", "tytuł operacji", "kwota", "waluta");
    //"Wypłata dywidendy PLAYWAY", "Wypłata dywidendy netto NVO 73% PLN"
    private static final Pattern DIVIDEND = Pattern.compile("^Wypłata dywidendy(?: netto| brutto)? (\\S+)");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<CSVRecord> records = CsvFile.read(fileStream);
        Map<String, Integer> columns = records.isEmpty() ? Map.of() : PolishBrokerFile.columns(records.getFirst());
        boolean trades = columns.keySet().containsAll(TRADES);
        if (!trades && !columns.keySet().containsAll(MONEY)) {
            throw new FileFormatException("This doesn't look like a file with trades or money operations from BOSSA");
        }
        ParsedFile file = new ParsedFile();
        for (int i = 1; i < records.size(); i++) {
            CSVRecord row = records.get(i);
            if (CsvFile.isEmpty(row)) continue;
            file.addRow(i + 1, () -> trades ? parseTrade(row, columns, file) : parseMoney(row, columns, file));
        }
        return file;
    }

    private ParsedTransaction parseTrade(CSVRecord row, Map<String, Integer> columns, ParsedFile file) {
        String isin = CsvFile.cell(row, columns.get("isin"));
        String currency = currency(CsvFile.cell(row, columns.get("waluta")));
        String commission = CsvFile.cell(row, columns.get("prowizja"));
        return PolishBrokerFile.transaction(new PolishBrokerFile.Trade(
                //The file has no IDs. The time has seconds, and one order filled in parts has several rows.
                file.buildId(row.stream().toArray()),
                PolishBrokerFile.time(CsvFile.cell(row, columns.get("data"))),
                PolishBrokerFile.side(CsvFile.cell(row, columns.get("-"))),
                CsvFile.cell(row, columns.get("papier")),
                isin.isEmpty() ? null : isin,
                CsvFile.cell(row, columns.get("ilość")),
                CsvFile.cell(row, columns.get("cena")),
                currency,
                PolishBrokerFile.number(CsvFile.cell(row, columns.get("wartość"))),
                commission.isEmpty() ? BigDecimal.ZERO : PolishBrokerFile.number(commission),
                currency));
    }

    private ParsedTransaction parseMoney(CSVRecord row, Map<String, Integer> columns, ParsedFile file) {
        String title = CsvFile.cell(row, columns.get("tytuł operacji"));
        LocalDate day = PolishBrokerFile.day(CsvFile.cell(row, columns.get("data")).split(" ")[0]);
        BigDecimal amount = PolishBrokerFile.number(CsvFile.cell(row, columns.get("kwota")));
        TransactionType type = typeOf(title, amount.signum() > 0);
        if (amount.signum() == 0) throw RowException.skipped("No money moved, so it changes nothing");
        if (amount.signum() < 0 && (type == TransactionType.DIVIDEND || type == TransactionType.INTEREST)
                || amount.signum() > 0 && type == TransactionType.FEE) {
            throw RowException.skipped("Corrections aren't supported yet");
        }
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                .externalId(file.buildId(row.stream().toArray()))
                .transactionType(type)
                .transactionDate(day)
                .amount(amount.abs())
                .currency(currency(CsvFile.cell(row, columns.get("waluta"))));
        Matcher dividend = DIVIDEND.matcher(title);
        if (dividend.find()) {
            String name = dividend.group(1);
            WarsawNames.Share share = WarsawNames.of(name);
            transaction.instrumentName(name).instrumentType(PolishBrokerFile.kindOf(name))
                    .isin(share == null ? null : share.isin()).ticker(share == null ? null : share.ticker());
        }
        return transaction.build();
    }

    //What a title names after these words can be the user's own, so an unknown one isn't repeated
    private static TransactionType typeOf(String title, boolean received) {
        if (title.contains("Rozliczenie transakcji")) throw RowException.skipped("The trades are in the other file");
        if (DIVIDEND.matcher(title).find()) return TransactionType.DIVIDEND;
        if (title.contains("Wymiana waluty")) return received ? TransactionType.CONVERSION_IN : TransactionType.CONVERSION_OUT;
        if (title.contains("Przelew") || title.contains("przekroczony limit")) {
            return received ? TransactionType.DEPOSIT : TransactionType.WITHDRAWAL;
        }
        if (title.startsWith("Opłata za") || title.startsWith("Rozliczenie oferty - prowizja")) return TransactionType.FEE;
        //A part of a commission given back is money the account earned, and so is what a bond pays
        if (title.startsWith("Zwrot prowizji") || title.startsWith("Wypłata odsetek") || title.startsWith("Wypłata kuponu")) {
            return TransactionType.INTEREST;
        }
        if (title.startsWith("Zapisy na ") || title.startsWith("Zwrot nadpłaty")) throw RowException.failed(PolishBrokerFile.OFFERING);
        if (title.startsWith("Wykup") || title.startsWith("Rozliczenie oferty")) throw RowException.failed(PolishBrokerFile.BOUGHT_BACK);
        if (title.startsWith("Obniżenie wartości nominalnej")) throw RowException.skipped(CompanyChange.REASON);
        throw RowException.unknown();
    }

    private static String currency(String text) {
        return text.isEmpty() ? "PLN" : text;
    }
}
