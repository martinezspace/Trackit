package com.trackit.investmentservice.csv;

import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The report of transactions from PKO's brokerage house. It has only trades: PKO gives no file with the money, so an
 * account there is counted as if every purchase was paid from outside it (InvestmentAccount.hasOnlyTrades).
 */
@Component
public class PkoBrokerParser implements CsvParser {

    //Names of the columns from 2026, and from 2021
    private static final List<String> TIME = List.of("czas zawarcia");
    private static final List<String> NAME = List.of("walor", "walor(portfel)");
    private static final List<String> SIDE = List.of("oferta");
    private static final List<String> QUANTITY = List.of("ilość");
    private static final List<String> PRICE = List.of("kurs");
    private static final List<String> PRICE_CURRENCY = List.of("waluta kurs", "kurs - waluta", "waluta notowania");
    private static final List<String> VALUE = List.of("wartość");
    private static final List<String> VALUE_CURRENCY = List.of("waluta wartość", "wartość - waluta");
    private static final List<String> COMMISSION = List.of("prowizja");
    private static final List<String> COMMISSION_CURRENCY = List.of("waluta prowizja", "prowizja - waluta");
    private static final List<String> ID = List.of("numer transakcji", "nr.transakcji");
    private static final List<String> STATUS = List.of("status zlecenia");
    private static final List<List<String>> NEEDED = List.of(TIME, NAME, SIDE, QUANTITY, PRICE, VALUE, ID);

    private static final Set<String> DONE = Set.of("", "zrealizowane", "wykonane");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<CSVRecord> records = CsvFile.read(fileStream);
        for (int header = 0; header < records.size(); header++) {
            Map<String, Integer> columns = PolishBrokerFile.columns(records.get(header));
            if (NEEDED.stream().allMatch(each -> each.stream().anyMatch(columns::containsKey))) return readRows(records, header, columns);
        }
        throw new FileFormatException("This doesn't look like a report of transactions from PKO's brokerage house");
    }

    private ParsedFile readRows(List<CSVRecord> records, int header, Map<String, Integer> columns) {
        ParsedFile file = new ParsedFile();
        for (int i = header + 1; i < records.size(); i++) {
            CSVRecord row = records.get(i);
            //The last row adds everything up, without a day or a name
            boolean sums = cell(row, columns, TIME).isEmpty() && cell(row, columns, NAME).isEmpty();
            if (!sums) file.addRow(i + 1, () -> parseTrade(row, columns, file));
        }
        return file;
    }

    private ParsedTransaction parseTrade(CSVRecord row, Map<String, Integer> columns, ParsedFile file) {
        if (!DONE.contains(cell(row, columns, STATUS).toLowerCase(Locale.ROOT))) {
            throw RowException.skipped("The exchange cancelled this trade");
        }
        String currency = orZloty(cell(row, columns, VALUE_CURRENCY));
        String priceCurrency = cell(row, columns, PRICE_CURRENCY);
        String commission = cell(row, columns, COMMISSION);
        BigDecimal charged = commission.isEmpty() ? BigDecimal.ZERO : PolishBrokerFile.number(commission);
        String commissionCurrency = cell(row, columns, COMMISSION_CURRENCY);
        if (charged.signum() != 0 && !commissionCurrency.isEmpty() && !commissionCurrency.equals(currency)) {
            throw RowException.failed("The commission is in another currency than the value");
        }
        String id = cell(row, columns, ID);
        String side = cell(row, columns, SIDE);
        String name = cell(row, columns, NAME);
        String quantity = cell(row, columns, QUANTITY);
        String price = cell(row, columns, PRICE);
        String value = cell(row, columns, VALUE);
        return PolishBrokerFile.transaction(new PolishBrokerFile.Trade(
                file.buildId(id, side.isEmpty() ? "" : side.substring(0, 1), name, quantity, price, value),
                PolishBrokerFile.time(cell(row, columns, TIME)), PolishBrokerFile.side(side), name, null, quantity, price,
                priceCurrency.isEmpty() ? currency : priceCurrency, PolishBrokerFile.number(value), charged, currency));
    }

    private static String cell(CSVRecord row, Map<String, Integer> columns, List<String> names) {
        return names.stream().filter(columns::containsKey).findFirst().map(name -> CsvFile.cell(row, columns.get(name))).orElse("");
    }

    private static String orZloty(String currency) {
        return currency.isEmpty() ? "PLN" : currency;
    }
}
