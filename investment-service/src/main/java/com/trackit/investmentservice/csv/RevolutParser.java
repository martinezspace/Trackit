package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The account statement of Revolut's investments, "Date,Ticker,Type,Quantity,Price per share,Total Amount,...". A share
 * has only a ticker, without its name, ISIN or market.
 */
@Component
public class RevolutParser implements CsvParser {

    private static final List<String> NEEDED = List.of("date", "ticker", "type", "quantity", "price per share", "total amount", "currency");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<CSVRecord> records = CsvFile.read(fileStream);
        Map<String, Integer> columns = new HashMap<>();
        if (!records.isEmpty()) {
            for (int i = 0; i < records.getFirst().size(); i++) columns.put(records.getFirst().get(i).toLowerCase(Locale.ROOT), i);
        }
        if (!columns.keySet().containsAll(NEEDED)) {
            throw new FileFormatException("This doesn't look like the account statement of Revolut's investments");
        }
        ParsedFile file = new ParsedFile();
        for (int i = 1; i < records.size(); i++) {
            CSVRecord row = records.get(i);
            if (!CsvFile.isEmpty(row)) file.addRow(i + 1, () -> parseRow(row, columns, file));
        }
        return file;
    }

    private ParsedTransaction parseRow(CSVRecord row, Map<String, Integer> columns, ParsedFile file) {
        String kind = CsvFile.cell(row, columns.get("type")).toUpperCase(Locale.ROOT);
        String total = CsvFile.cell(row, columns.get("total amount"));
        String currency = CsvFile.cell(row, columns.get("currency"));
        String ticker = CsvFile.cell(row, columns.get("ticker"));
        String quantity = CsvFile.cell(row, columns.get("quantity"));
        TransactionType type = typeOf(kind);
        if (total.isEmpty()) throw RowException.failed("The row has no total");
        if (currency.length() != 3) throw RowException.failed("The row has no currency");
        BigDecimal amount = LocalNumbers.money(total);
        LocalDateTime time = time(CsvFile.cell(row, columns.get("date")));

        boolean trade = type == TransactionType.BUY || type == TransactionType.SELL;
        if ((trade || type == TransactionType.DIVIDEND) && ticker.isEmpty()) throw RowException.failed("The trade has no name");
        //A fee and money taken out have a minus. Anywhere else it means something is taken back, and so does a fee without.
        if (type == TransactionType.FEE ? amount.signum() > 0 : amount.signum() < 0 && type != TransactionType.WITHDRAWAL) {
            throw RowException.skipped("Corrections aren't supported yet");
        }
        String share = ticker.isEmpty() ? null : withMarket(ticker, currency);
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                .externalId(file.buildId(CsvFile.cell(row, columns.get("date")), kind, ticker, quantity, total, currency))
                .transactionType(type)
                .transactionDate(time.toLocalDate())
                .transactionTime(time.toLocalTime())
                .ticker(share)
                .instrumentName(share == null ? null : ticker)
                .amount(amount.abs())
                .currency(currency);
        if (trade) {
            String price = CsvFile.cell(row, columns.get("price per share"));
            if (quantity.isEmpty() || price.isEmpty()) throw RowException.failed("The trade has no quantity or price");
            LocalNumbers.Trade read = LocalNumbers.trade(quantity, price, false, amount);
            transaction.quantity(read.quantity()).price(read.price()).priceCurrency(currency);
        }
        return transaction.build();
    }

    private static TransactionType typeOf(String kind) {
        //"BUY - MARKET", "SELL - LIMIT"
        if (kind.startsWith("BUY")) return TransactionType.BUY;
        if (kind.startsWith("SELL")) return TransactionType.SELL;
        //Between Revolut's own companies
        if (kind.startsWith("TRANSFER FROM REVOLUT")) throw RowException.skipped("Moves inside the same account don't change it");
        if (kind.contains("SPLIT") || kind.startsWith("MERGER") || kind.startsWith("SPINOFF") || kind.startsWith("SPIN-OFF")) {
            throw RowException.skipped(CompanyChange.REASON);
        }
        return switch (kind) {
            case "DIVIDEND" -> TransactionType.DIVIDEND;
            case "CASH TOP-UP" -> TransactionType.DEPOSIT;
            case "CASH WITHDRAWAL" -> TransactionType.WITHDRAWAL;
            case "CUSTODY FEE", "ROBO MANAGEMENT FEE" -> TransactionType.FEE;
            default -> throw RowException.unknown(kind);
        };
    }

    //What trades in dollars is on an American exchange, and with that the share is the same one as at other brokers.
    //In euros it can be on any of several, so it stays as it is.
    private static String withMarket(String ticker, String currency) {
        return "USD".equals(currency) && ticker.indexOf('.') < 0 ? ticker + ".US" : ticker;
    }

    private static LocalDateTime time(String text) {
        try {
            return PolishTime.fromUtc(OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime());
        } catch (DateTimeParseException e) {
            throw RowException.failed("The time isn't a date");
        }
    }
}
