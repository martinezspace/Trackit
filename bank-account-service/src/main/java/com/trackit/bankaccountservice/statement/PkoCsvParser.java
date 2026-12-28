package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementCollector.Account;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.trackit.bankaccountservice.statement.StatementText.accountNumber;
import static com.trackit.bankaccountservice.statement.StatementText.amount;
import static com.trackit.bankaccountservice.statement.StatementText.cell;
import static com.trackit.bankaccountservice.statement.StatementText.text;

/**
 * The CSV history from PKO BP's iPKO. It doesn't say whose account it is or its number. After the balance come cells
 * without a header, each with its own name in front, in an order that depends on the kind of payment:
 * "Nazwa odbiorcy : JAN NOWAK", "Lokalizacja : Adres : SHOP 12 Miasto : MIASTO Kraj : POLSKA".
 */
@Component
public class PkoCsvParser implements StatementParser {

    private static final List<String> HEADER = List.of("data operacji", "data waluty", "typ transakcji", "kwota", "waluta");
    private static final int BALANCE = 5;
    private static final int DETAILS = 6;
    private static final Pattern NAMED = Pattern.compile("^([\\p{L} ]+?)\\s*:\\s*(.*)$", Pattern.DOTALL);
    //The parts of a place come in any order
    private static final Pattern SHOP = Pattern.compile("Adres\\s*:\\s*(.*?)(?:\\s*(?:Miasto|Kraj)\\s*:.*)?", Pattern.DOTALL);

    @Override
    public StatementFormat format() {
        return StatementFormat.PKO_CSV;
    }

    @Override
    public boolean recognises(String file) {
        List<CSVRecord> first = StatementText.records(file.lines().findFirst().orElse(""), StatementText.commaOrTab(file));
        if (first.isEmpty()) return false;
        return IntStream.range(0, HEADER.size())
                .allMatch(i -> cell(first.getFirst(), i).toLowerCase(Locale.ROOT).equals(HEADER.get(i)));
    }

    @Override
    public List<ParsedStatement> parse(String file) {
        List<CSVRecord> records = StatementText.records(file, StatementText.commaOrTab(file));
        StatementCollector accounts = new StatementCollector(null);
        for (int i = 1; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            if (StatementText.isEmpty(record)) continue;
            Account account = new Account(null, null, cell(record, 4));
            String kind = cell(record, 2);
            //Money held for a card payment. It has no day yet, and comes again once it's settled.
            if (kind.toLowerCase(Locale.ROOT).startsWith("blokada") || cell(record, 0).isEmpty() && !kind.isEmpty()) {
                if (account.currency().length() == 3) accounts.pending(account);
                continue;
            }
            try {
                if (account.currency().length() != 3) throw new NumberFormatException();
                String balance = cell(record, BALANCE);
                accounts.add(account, new StatementRow(i + 1, LocalDate.parse(cell(record, 0)), day(cell(record, 1)),
                        text(kind + " " + title(record)), otherParty(record),
                        Stream.of("rachunek nadawcy", "rachunek odbiorcy").map(name -> named(record, name))
                                .filter(value -> value != null).findFirst().map(StatementText::accountNumber).orElse(null),
                        amount(cell(record, 3)), balance.isEmpty() ? null : amount(balance)));
            } catch (DateTimeParseException | NumberFormatException e) {
                accounts.failed(i + 1, StatementText.UNREADABLE);
            }
        }
        return accounts.statements();
    }

    private static LocalDate day(String value) {
        return value.isEmpty() ? null : LocalDate.parse(value);
    }

    private static String title(CSVRecord record) {
        String title = named(record, "tytuł");
        if (title != null) return title;
        //Only what isn't somebody's name, address or number
        return details(record).filter(value -> !NAMED.matcher(value).matches()).collect(Collectors.joining(" "));
    }

    private static String otherParty(CSVRecord record) {
        for (String name : List.of("nazwa nadawcy", "nazwa odbiorcy")) {
            String party = named(record, name);
            if (party != null) return StatementText.firstPart(party);
        }
        String place = named(record, "lokalizacja");
        if (place == null) return null;
        int address = place.indexOf("Adres");
        Matcher shop = SHOP.matcher(address < 0 ? "" : place.substring(address));
        return shop.matches() ? text(shop.group(1)) : text(place);
    }

    private static String named(CSVRecord record, String name) {
        return details(record).map(NAMED::matcher).filter(Matcher::matches)
                .filter(cell -> cell.group(1).strip().toLowerCase(Locale.ROOT).equals(name))
                .map(cell -> cell.group(2).strip()).filter(value -> !value.isEmpty()).findFirst().orElse(null);
    }

    private static Stream<String> details(CSVRecord record) {
        return IntStream.range(DETAILS, record.size()).mapToObj(i -> cell(record, i)).filter(value -> !value.isEmpty());
    }
}
