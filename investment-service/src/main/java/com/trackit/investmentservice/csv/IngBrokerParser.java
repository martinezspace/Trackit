package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ING's brokerage house gives two files, read by this one parser: historiaTransakcji has the trades, and
 * historiaFinansowa the money. Neither has a header, so columns are known by their place. The money of a trade is in
 * both, and counts only from the first.
 */
@Component
public class IngBrokerParser implements CsvParser {

    //Data transakcji;Numer zlecenia;Papier;Kierunek;Ilość;Kurs;Wartość;Prowizja;Wartość z prowizją
    private static final int TRADE_COLUMNS = 9;
    //Lp;Data;Kategoria;Opis;Kwota;Saldo;Waluta, the newest first
    private static final int MONEY_COLUMNS = 7;
    private static final Pattern TIME = Pattern.compile("\\d{2}-\\d{2}-\\d{4} \\d{2}[:-]\\d{2}[:-]\\d{2}");
    private static final Pattern DAY = Pattern.compile("\\d{2}-\\d{2}-\\d{4}");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");

    private static final String EVENT = " ([A-Z]{2}[A-Z0-9]{9}\\d): (\\S+) x (\\S+) ([A-Z]{3}) - ";
    //"DVCA Dywidenda pieniężna PLPKN0000018: 105 x 4,15 PLN - rozliczenie", and the same with "podatek" for the tax
    private static final Pattern DIVIDEND = Pattern.compile("^(?:Anulata: )?(?:\\w+ )?Dywidenda pieniężna" + EVENT + "(rozliczenie|podatek)$");
    //"LAP1 Wykup przymusowy GB00B1YKG049: 360 x 2,35 GBP - rozliczenie": the shares are gone, for that price
    private static final Pattern BUYOUT = Pattern.compile("^(?:\\w+ )?Wykup przymusowy" + EVENT + "rozliczenie$");
    //Money set aside for an order and given back. "Blokada;PZE/..." isn't one: that's what a transfer out is called.
    private static final Pattern SET_ASIDE = Pattern.compile("^(Blokada pod|Zwolnienie blokady|Aktualizacja blokady|"
            + "Anulata zlecenia|Modyfikacja zlecenia|Anulowanie zapisu)");
    private static final Set<String> BALANCES = Set.of("Saldo początkowe", "Saldo końcowe");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<CSVRecord> records = CsvFile.read(fileStream);
        //Files from before 2023 have a header
        int first = !records.isEmpty() && records.getFirst().get(0).equalsIgnoreCase("Data transakcji") ? 1 : 0;
        CSVRecord row = records.size() > first ? records.get(first) : null;
        ParsedFile file = new ParsedFile();
        if (row != null && row.size() >= TRADE_COLUMNS && TIME.matcher(row.get(0)).matches()) {
            for (int i = first; i < records.size(); i++) {
                CSVRecord each = records.get(i);
                if (!CsvFile.isEmpty(each)) file.addRow(i + 1, () -> parseTrade(each, file));
            }
        } else if (row != null && row.size() >= MONEY_COLUMNS && DAY.matcher(row.get(1)).matches()
                && CURRENCY.matcher(row.get(6)).matches()) {
            readMoney(records, file);
        } else {
            throw new FileFormatException("This doesn't look like a history of transactions or money from ING's brokerage house");
        }
        return file;
    }

    private ParsedTransaction parseTrade(CSVRecord row, ParsedFile file) {
        if (row.size() < TRADE_COLUMNS) throw RowException.failed("The row has too few columns");
        String commission = row.get(7);
        //ING trades only in złoty. One order filled in parts has several rows with its number.
        return PolishBrokerFile.transaction(new PolishBrokerFile.Trade(
                file.buildId(row.get(0), row.get(1), row.get(2), row.get(3), row.get(4), row.get(5), row.get(6), commission),
                PolishBrokerFile.time(row.get(0)), PolishBrokerFile.side(row.get(3)), row.get(2), null, row.get(4), row.get(5), "PLN",
                PolishBrokerFile.number(row.get(6)), commission.isEmpty() ? BigDecimal.ZERO : PolishBrokerFile.number(commission), "PLN"));
    }

    private void readMoney(List<CSVRecord> records, ParsedFile file) {
        List<TakenBack.Entry> entries = new ArrayList<>();
        for (int i = 0; i < records.size(); i++) {
            CSVRecord row = records.get(i);
            Matcher dividend = DIVIDEND.matcher(CsvFile.cell(row, 3));
            if (!dividend.find()) continue;
            String amount = CsvFile.cell(row, 4).replaceAll("[^\\d.-]", "");
            if (amount.matches("-?\\d+(\\.\\d+)?")) {
                entries.add(new TakenBack.Entry(i, dividend.group(1) + dividend.group(5) + row.get(6), new BigDecimal(amount)));
            }
        }
        Set<Integer> takenBack = TakenBack.rows(entries);
        for (int i = 0; i < records.size(); i++) {
            CSVRecord row = records.get(i);
            if (CsvFile.isEmpty(row) || BALANCES.contains(CsvFile.cell(row, 3))) continue;
            boolean cancelled = takenBack.contains(i);
            file.addRow(i + 1, () -> {
                if (cancelled) throw RowException.skipped(TakenBack.REASON);
                return parseMoney(row, file);
            });
        }
    }

    private ParsedTransaction parseMoney(CSVRecord row, ParsedFile file) {
        if (row.size() < MONEY_COLUMNS) throw RowException.failed("The row has too few columns");
        String text = row.get(3);
        if (text.startsWith("Rozliczenie transakcji")) throw RowException.skipped("The trades are in the other file");
        if (SET_ASIDE.matcher(text).find()) throw RowException.skipped("Money set aside for an order isn't a transaction");
        BigDecimal amount = PolishBrokerFile.number(row.get(4));
        if (amount.signum() == 0) throw RowException.skipped("No money moved, so it changes nothing");
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                //Not the first column, which counts the rows of this one file. The balance tells equal payments apart.
                .externalId(file.buildId(row.get(1), text, row.get(4), row.get(5), row.get(6)))
                .transactionDate(PolishBrokerFile.day(row.get(1)))
                .amount(amount.abs())
                .currency(row.get(6));

        Matcher dividend = DIVIDEND.matcher(text);
        if (dividend.find()) {
            boolean tax = dividend.group(5).equals("podatek");
            if (tax == amount.signum() > 0) throw RowException.skipped("Corrections aren't supported yet");
            return transaction.transactionType(tax ? TransactionType.TAX : TransactionType.DIVIDEND)
                    .isin(dividend.group(1)).instrumentName(WarsawNames.nameOf(dividend.group(1))).build();
        }
        Matcher buyout = BUYOUT.matcher(text);
        if (buyout.find() && amount.signum() > 0) {
            LocalNumbers.Trade sold = LocalNumbers.trade(buyout.group(2), buyout.group(3), false, amount);
            return transaction.transactionType(TransactionType.SELL).isin(buyout.group(1))
                    .quantity(sold.quantity()).price(sold.price()).priceCurrency(buyout.group(4)).build();
        }
        if (row.get(2).equalsIgnoreCase("Wpłaty/wypłaty")) {
            return transaction.transactionType(amount.signum() > 0 ? TransactionType.DEPOSIT : TransactionType.WITHDRAWAL).build();
        }
        //The text can hold a name or an account number, so it isn't repeated
        throw RowException.unknown();
    }
}
