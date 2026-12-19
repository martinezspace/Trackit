package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//mBank's eMakler gives two files, read by this one parser: the transaction history has the trades, and the
//financial history the money paid in. Everything else in the financial history is money set aside for an order
//and given back, which the trades already cover. The order history has no prices for market orders, so it's refused.
@Component
public class MbankEmaklerParser implements CsvParser {

    private static final String TRADES_HEADER = "Czas transakcji;";
    private static final String MONEY_HEADER = "Data;Opis;Kwota";
    private static final String ORDERS_TITLE = "Historia zleceń";
    //Polish time, as in mBank's own pages
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setDelimiter(';').setTrim(true).get();
    //"WYC.BK: 597978 POZ: 1770489 IKE ...": a transfer from the bank. The rest can name the owner, so it's never kept.
    private static final Pattern DEPOSIT = Pattern.compile("^WYC\\.BK: *(\\d+) +POZ: *(\\d+)");
    private static final Charset WINDOWS_1250 = Charset.forName("windows-1250");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<String> lines;
        try {
            lines = decode(fileStream.readAllBytes()).lines().toList();
        } catch (IOException | UncheckedIOException e) {
            throw new FileFormatException("This file isn't a valid CSV", e);
        }
        ParsedFile file = new ParsedFile();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith(TRADES_HEADER)) {
                readRows(lines, i, file, this::parseTrade);
                return file;
            }
            if (line.startsWith(MONEY_HEADER)) {
                readRows(lines, i, file, this::parseMoney);
                return file;
            }
            if (line.contains(ORDERS_TITLE)) {
                throw new FileFormatException("This is the order history, which has no prices for market orders. "
                        + "Import the transaction history and the financial history instead");
            }
        }
        throw new FileFormatException("This doesn't look like a transaction or financial history from eMakler");
    }

    private interface RowParser {
        ParsedTransaction parse(CSVRecord row, ParsedFile file);
    }

    private void readRows(List<String> lines, int header, ParsedFile file, RowParser parser) {
        for (int i = header + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) continue;
            //Rows are numbered as lines, counted from 1
            file.addRow(i + 1, () -> parser.parse(record(line), file));
        }
    }

    private CSVRecord record(String line) {
        try (CSVParser csv = CSVParser.parse(line, FORMAT)) {
            return csv.getRecords().getFirst();
        } catch (IOException | UncheckedIOException e) {
            throw RowException.failed("This row couldn't be read");
        }
    }

    //Czas transakcji;Papier;Giełda;K/S;Liczba;Kurs;Waluta;Prowizja;Waluta;Wartość;Waluta
    //Three columns are called "Waluta", so they're read by position
    private ParsedTransaction parseTrade(CSVRecord row, ParsedFile file) {
        if (row.size() < 11) throw RowException.failed("The row has too few columns");
        LocalDateTime time = time(row.get(0));
        String name = row.get(1);
        if (name.isEmpty()) throw RowException.failed("The trade has no name");
        TransactionType type = switch (row.get(3)) {
            case "K" -> TransactionType.BUY;
            case "S" -> TransactionType.SELL;
            default -> throw RowException.failed("The trade is neither a buy nor a sale");
        };
        BigDecimal quantity = number(row.get(4), "Liczba");
        BigDecimal price = number(row.get(5), "Kurs");
        BigDecimal commission = number(row.get(7), "Prowizja");
        BigDecimal value = number(row.get(9), "Wartość");
        String valueCurrency = row.get(10);
        if (commission.signum() != 0 && !row.get(8).equals(valueCurrency)) {
            throw RowException.failed("The commission is in another currency than the value");
        }
        //What moved on the account: a buy also costs the commission, and a sale brings in less by it
        BigDecimal amount = type == TransactionType.BUY ? value.add(commission) : value.subtract(commission);
        EmaklerNames.Share share = EmaklerNames.of(name);

        return ParsedTransaction.builder()
                //The file has no IDs. The time has seconds, and one order filled in parts has several rows.
                .externalId(file.buildId(row.get(0), name, row.get(2), row.get(3), row.get(4), row.get(5),
                        row.get(7), row.get(9)))
                .transactionType(type)
                .transactionDate(time.toLocalDate())
                .transactionTime(time.toLocalTime())
                .isin(share == null ? null : share.isin())
                .ticker(share == null ? null : share.ticker())
                .instrumentName(name)
                //Without a ticker it would be taken for a PPK fund
                .instrumentType(share == null ? InstrumentType.STOCK : null)
                .quantity(quantity)
                .price(price)
                .priceCurrency(emptyToNull(row.get(6)))
                .amount(amount)
                .currency(emptyToNull(valueCurrency))
                .fee(commission.signum() == 0 ? null : commission)
                .build();
    }

    //Data;Opis;Kwota
    private ParsedTransaction parseMoney(CSVRecord row, ParsedFile file) {
        if (row.size() < 3) throw RowException.failed("The row has too few columns");
        String description = row.get(1);
        if (description.startsWith("Blokada") || description.startsWith("Odblokowanie")
                || description.contains("Doblok.")) {
            throw RowException.skipped("Money set aside for an order isn't a transaction");
        }
        BigDecimal amount = number(row.get(2), "Kwota");
        Matcher deposit = DEPOSIT.matcher(description);
        //The description can hold a name and an address, so it isn't repeated
        if (!deposit.find() || amount.signum() <= 0) {
            throw RowException.unknown();
        }
        LocalDateTime time = time(row.get(0));
        return ParsedTransaction.builder()
                .externalId("deposit-" + deposit.group(1) + "-" + deposit.group(2))
                .transactionType(TransactionType.DEPOSIT)
                .transactionDate(time.toLocalDate())
                .transactionTime(time.toLocalTime())
                .amount(amount)
                .build();
    }

    private LocalDateTime time(String text) {
        try {
            return LocalDateTime.parse(text, TIME);
        } catch (DateTimeParseException e) {
            throw RowException.failed("The time isn't a date");
        }
    }

    //"1 421,79": spaces between thousands and a decimal comma
    private BigDecimal number(String text, String column) {
        String plain = text.replaceAll("[\\s\\u00a0]", "").replace(',', '.');
        if (plain.isEmpty()) throw RowException.failed("'" + column + "' is empty");
        try {
            return new BigDecimal(plain);
        } catch (NumberFormatException e) {
            throw RowException.failed("'" + column + "' isn't a number");
        }
    }

    //eMakler writes Windows' Polish characters, but a file saved again can be UTF-8
    private static String decode(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            return new String(bytes, WINDOWS_1250);
        }
    }

    private static String emptyToNull(String text) {
        return text.isEmpty() ? null : text;
    }
}
