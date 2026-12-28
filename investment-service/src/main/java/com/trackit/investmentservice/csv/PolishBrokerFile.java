package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What the files of Polish brokers have in common: how they write numbers and times, and what a trade in them is. */
final class PolishBrokerFile {

    //In a public offering the file has only money: what was paid, and what was given back
    static final String OFFERING = "Shares bought in a public offering can't be read yet, so they're missing here";
    static final String BOUGHT_BACK = "Shares that were bought back can't be read yet, so they still count as held";

    private static final List<DateTimeFormatter> DAYS = List.of(DateTimeFormatter.ofPattern("dd-MM-uuuu"),
            DateTimeFormatter.ofPattern("dd.MM.uuuu"), DateTimeFormatter.ISO_LOCAL_DATE);

    /** One trade as a file has it. The ISIN is null when the file doesn't say, and the value is without the commission. */
    record Trade(String id, LocalDateTime time, TransactionType type, String name, String isin, String quantity,
                 String price, String priceCurrency, BigDecimal value, BigDecimal commission, String currency) {
    }

    private PolishBrokerFile() {
    }

    static ParsedTransaction transaction(Trade trade) {
        if (trade.name().isEmpty()) throw RowException.failed("The trade has no name");
        if (trade.quantity().isEmpty() || trade.price().isEmpty()) throw RowException.failed("The trade has no quantity or price");
        //The value tells how "1.000" is meant. It also shows a bond, whose price is in percent, which isn't read yet.
        LocalNumbers.Trade read = trade.currency().equals(trade.priceCurrency())
                ? LocalNumbers.trade(trade.quantity(), trade.price(), false, trade.value())
                : new LocalNumbers.Trade(number(trade.quantity()), number(trade.price()));
        if (read.quantity().signum() <= 0 || read.price().signum() <= 0) throw RowException.failed("The trade has no quantity or price");
        BigDecimal commission = trade.commission().abs();
        WarsawNames.Share share = WarsawNames.of(trade.name());
        //A file's own ISIN decides. The list only adds the ticker when it means the same share.
        boolean listed = share != null && (trade.isin() == null || trade.isin().equals(share.isin()));
        return ParsedTransaction.builder()
                .externalId(trade.id())
                .transactionType(trade.type())
                .transactionDate(trade.time().toLocalDate())
                .transactionTime(trade.time().toLocalTime())
                .isin(trade.isin() != null ? trade.isin() : listed ? share.isin() : null)
                .ticker(listed ? share.ticker() : null)
                .instrumentName(trade.name())
                //Without an ISIN and a ticker it would be taken for a PPK fund
                .instrumentType(kindOf(trade.name()))
                .quantity(read.quantity())
                .price(read.price())
                .priceCurrency(trade.priceCurrency())
                //What moved on the account: a buy also costs the commission, and a sale brings in less by it
                .amount(trade.type() == TransactionType.BUY ? trade.value().add(commission) : trade.value().subtract(commission))
                .currency(trade.currency())
                .fee(commission.signum() == 0 ? null : commission)
                .build();
    }

    //The exchange's names of ETFs all start with it
    static InstrumentType kindOf(String name) {
        return name.toUpperCase(Locale.ROOT).startsWith("ETF") ? InstrumentType.ETF : InstrumentType.STOCK;
    }

    static TransactionType side(String text) {
        return switch (text.toUpperCase(Locale.ROOT)) {
            case "K", "KUPNO" -> TransactionType.BUY;
            case "S", "SPRZEDAŻ" -> TransactionType.SELL;
            default -> throw RowException.failed("The trade is neither a buy nor a sale");
        };
    }

    //"1 421,79", "1.421,79" and "24.63", which ING writes in one row
    static BigDecimal number(String text) {
        if (text.isBlank()) throw RowException.failed("An amount isn't a number");
        return LocalNumbers.money(text);
    }

    //"29-08-2023 14:25:33", "2021-10-06 16:26:34", "25.02.2026 10:00:00", and "09-00-00" for the time in ING's older files
    static LocalDateTime time(String text) {
        String[] parts = text.split("\\s+");
        try {
            LocalTime time = parts.length < 2 ? LocalTime.MIDNIGHT : LocalTime.parse(parts[1].replace('-', ':'));
            return day(parts[0]).atTime(time);
        } catch (DateTimeParseException e) {
            throw RowException.failed("The time isn't a date");
        }
    }

    static LocalDate day(String text) {
        for (DateTimeFormatter each : DAYS) {
            try {
                return LocalDate.parse(text, each);
            } catch (DateTimeParseException e) {
                //Tried with the next one
            }
        }
        throw RowException.failed("The time isn't a date");
    }

    static Map<String, Integer> columns(CSVRecord header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) columns.putIfAbsent(header.get(i).toLowerCase(Locale.ROOT), i);
        return columns;
    }
}
