package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class Trading212StandardParser implements CsvParser {

    //Newer exports call it "Time (UTC)" and add +00:00. Some have milliseconds.
    private static final List<String> TIME_COLUMNS = List.of("Time (UTC)", "Time");
    private static final DateTimeFormatter DATE_TIME_FORMAT = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
            .appendPattern("[xxx]")
            .toFormatter();

    private static final List<String> FEE_COLUMNS = List.of(
            "Currency conversion fee", "Transaction fee", "Finra fee",
            "Stamp duty", "Stamp duty reserve tax", "French transaction tax");

    @Override
    public ParsedFile parse(InputStream csvStream) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();

        try (CSVParser csv = CSVParser.parse(withoutByteOrderMark(csvStream), format)) {
            List<String> columns = csv.getHeaderNames();
            if (!columns.contains("Action") || TIME_COLUMNS.stream().noneMatch(columns::contains)) {
                throw new FileFormatException("This doesn't look like a Trading 212 export: "
                        + "it has no 'Action' and 'Time' columns");
            }
            ParsedFile file = new ParsedFile();
            for (CSVRecord row : csv) {
                //The header is row 1
                file.addRows((int) row.getRecordNumber() + 1, () -> isConversion(row)
                        ? parseConversion(row, file) : List.of(parseRow(row, file)));
            }
            return file;
        } catch (IOException | UncheckedIOException | IllegalArgumentException e) {
            throw new FileFormatException("This file isn't a valid CSV", e);
        }
    }

    private ParsedTransaction parseRow(CSVRecord row, ParsedFile file) {
        TransactionType type = toType(text(row, "Action"));
        //Shares that leave for another broker have the average price that was paid for them, not what they are worth
        boolean trade = type == TransactionType.BUY || type == TransactionType.SELL
                || type == TransactionType.TRANSFER_OUT;
        LocalDateTime time = dateTime(row);
        Money total = money(row, "Total");
        Money price = inMainUnit(money(row, "Price / share"));
        BigDecimal quantity = decimal(row, "No. of shares");

        if (trade) {
            if (text(row, "ISIN").isEmpty()) throw RowException.failed("The trade has no ISIN");
            if (quantity == null || price == null) throw RowException.failed("The trade has no quantity or price");
            if (price.currency() == null) throw RowException.failed("The trade has no price currency");
            //Exports can leave the total out. Only correct when nothing was converted, so it stays in the price currency.
            if (total == null) {
                total = new Money(quantity.multiply(price.amount()).setScale(2, RoundingMode.HALF_UP), price.currency());
            }
        }
        if (total == null) throw RowException.failed("The row has no total");

        //Trades and withdrawals can have a minus. Anywhere else it means money taken back.
        if (!trade && type != TransactionType.WITHDRAWAL && total.amount().signum() < 0) {
            throw RowException.skipped("Corrections aren't supported yet");
        }

        String externalId = text(row, "ID");
        if (externalId.isEmpty()) {
            externalId = file.buildId(text(row, "Action"), time, text(row, "ISIN"),
                    text(row, "Ticker"), ExcelTable.plain(total.amount()), total.currency());
        }

        Money tax = money(row, "Withholding tax");
        boolean taxed = tax != null && tax.amount().signum() != 0;

        return ParsedTransaction.builder()
                .externalId(externalId)
                .transactionType(type)
                .transactionDate(time.toLocalDate())
                .transactionTime(time.toLocalTime())
                .isin(emptyToNull(text(row, "ISIN")))
                .ticker(emptyToNull(text(row, "Ticker")))
                .instrumentName(emptyToNull(text(row, "Name")))
                .quantity(quantity)
                .price(price == null ? null : price.amount())
                .priceCurrency(price == null ? null : price.currency())
                .amount(total.amount().abs())
                .currency(total.currency())
                .fee(fees(row, total.currency()))
                .tax(taxed ? tax.amount().abs() : null)
                .taxCurrency(taxed ? tax.currency() : null)
                .build();
    }

    private static boolean isConversion(CSVRecord row) {
        return row.get("Action").equalsIgnoreCase("currency conversion");
    }

    //One row for both sides: what was given and what it became. Nothing is paid in or out.
    private List<ParsedTransaction> parseConversion(CSVRecord row, ParsedFile file) {
        LocalDateTime time = dateTime(row);
        Money from = money(row, "Currency conversion from amount");
        Money to = money(row, "Currency conversion to amount");
        if (from == null || to == null || from.currency() == null || to.currency() == null) {
            throw RowException.failed("The currency conversion doesn't say what was exchanged");
        }
        BigDecimal given = from.amount().abs();
        BigDecimal received = to.amount().abs();
        //Neither side includes the fee
        BigDecimal feeFrom = fees(row, from.currency());
        BigDecimal feeTo = fees(row, to.currency());
        if (feeFrom != null) given = given.add(feeFrom);
        if (feeTo != null) received = received.subtract(feeTo);

        String externalId = text(row, "ID");
        if (externalId.isEmpty()) {
            externalId = file.buildId(text(row, "Action"), time, ExcelTable.plain(given), from.currency(),
                    ExcelTable.plain(received), to.currency());
        }
        ParsedTransaction out = ParsedTransaction.builder()
                .externalId(externalId)
                .transactionType(TransactionType.CONVERSION_OUT)
                .transactionDate(time.toLocalDate())
                .transactionTime(time.toLocalTime())
                .amount(given)
                .currency(from.currency())
                .fee(feeFrom)
                .build();
        return List.of(out, out.toBuilder()
                .externalId(externalId + "-to")
                .transactionType(TransactionType.CONVERSION_IN)
                .amount(received)
                .currency(to.currency())
                .fee(feeTo)
                .build());
    }

    private TransactionType toType(String action) {
        String name = action.toLowerCase();
        //Market, limit, stop and stop limit orders
        if (name.endsWith(" buy")) return TransactionType.BUY;
        if (name.endsWith(" sell")) return TransactionType.SELL;
        //"Dividend (Ordinary)", "Dividend (Bonus)" and others
        if (name.startsWith("dividend")) return TransactionType.DIVIDEND;
        return switch (name) {
            case "transfer out" -> TransactionType.TRANSFER_OUT;
            case "transfer in" ->
                    throw RowException.skipped("Moving shares from another broker isn't supported yet");
            case "deposit" -> TransactionType.DEPOSIT;
            case "withdrawal" -> TransactionType.WITHDRAWAL;
            case "interest on cash", "lending interest" -> TransactionType.INTEREST;
            default -> throw RowException.unknown(action);
        };
    }

    private record Money(BigDecimal amount, String currency) {}

    //The currency is in its own column, or in the header of older exports: "Total (EUR)"
    private Money money(CSVRecord row, String column) {
        if (row.isMapped(column)) {
            BigDecimal amount = decimal(row, column);
            return amount == null ? null : new Money(amount, emptyToNull(text(row, "Currency (" + column + ")")));
        }
        Pattern withCurrency = Pattern.compile(Pattern.quote(column) + " \\(([A-Z]{3})\\)");
        for (String header : row.getParser().getHeaderNames()) {
            Matcher matcher = withCurrency.matcher(header);
            if (matcher.matches()) {
                BigDecimal amount = decimal(row, header);
                return amount == null ? null : new Money(amount, matcher.group(1));
            }
        }
        return null;
    }

    //London prices are in pence, shown as GBX
    private Money inMainUnit(Money price) {
        if (price == null || !"GBX".equals(price.currency())) return price;
        return new Money(price.amount().movePointLeft(2), "GBP");
    }

    //Only informational, because the total already includes them
    //Fees in another currency than the total are left out, since they can't be added up
    private BigDecimal fees(CSVRecord row, String currency) {
        BigDecimal sum = BigDecimal.ZERO;
        for (String column : FEE_COLUMNS) {
            Money fee = money(row, column);
            if (fee != null && currency != null && currency.equals(fee.currency())) {
                sum = sum.add(fee.amount().abs());
            }
        }
        return sum.signum() == 0 ? null : sum;
    }

    private LocalDateTime dateTime(CSVRecord row) {
        String text = TIME_COLUMNS.stream().map(column -> text(row, column))
                .filter(value -> !value.isEmpty()).findFirst().orElse("");
        try {
            TemporalAccessor time = DATE_TIME_FORMAT.parseBest(text, OffsetDateTime::from, LocalDateTime::from);
            //Older exports are in UTC too, they just don't say so
            return PolishTime.fromUtc(time instanceof OffsetDateTime withOffset
                    ? withOffset.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime()
                    : (LocalDateTime) time);
        } catch (DateTimeParseException e) {
            throw RowException.failed("'Time' isn't a date");
        }
    }

    private BigDecimal decimal(CSVRecord row, String column) {
        String text = text(row, column);
        if (text.isEmpty()) return null;
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw RowException.failed("'" + column + "' isn't a number");
        }
    }

    //Empty when the column or the value is missing
    private String text(CSVRecord row, String column) {
        return row.isSet(column) ? row.get(column) : "";
    }

    private String emptyToNull(String text) {
        return text.isEmpty() ? null : text;
    }

    private BufferedReader withoutByteOrderMark(InputStream stream) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        reader.mark(1);
        if (reader.read() != '﻿') reader.reset();
        return reader;
    }
}
