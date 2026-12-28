package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.TransactionType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class XtbStandardParser implements CsvParser {

    private static final String CASH_OPERATION_SHEET = "Cash Operations";
    private static final String OPEN_POSITIONS_SHEET = "Open Positions";

    //Matches "OPEN BUY 0.284 @ 457.45", "OPEN BUY 14/14.3522 @ 457.45" and "OPEN BUY META.US 14 @ 457.45"
    //The number before the slash is this row's part of the order
    private static final Pattern COMMENT_PATTERN = Pattern.compile(
            "(?:OPEN|CLOSE)\\s+(?:BUY|SELL)\\s+(?:\\S+\\s+)?([\\d.]+)(?:/[\\d.]+)?\\s+@\\s+([\\d.]+)");

    @Override
    public ParsedFile parse(InputStream fileStream) {
        try (Workbook workbook = WorkbookFactory.create(fileStream)) {
            Sheet sheet = workbook.getSheet(CASH_OPERATION_SHEET);
            if (sheet == null) {
                throw new FileFormatException("This file has no 'Cash Operations' sheet");
            }
            ParsedFile file = new ParsedFile();
            ExcelTable operations =
                    ExcelTable.find(sheet, "Type", "Ticker", "Instrument", "Time", "Amount", "ID", "Comment");
            operations.forEachRow(row -> file.addRow(row.number(), () -> parseRow(row, file)));
            XtbMovedShares.find(workbook, operations)
                    .forEach(position -> file.addRow(position.rowNumber(), () -> parseMovedShares(position)));
            file.setListedHoldings(listedHoldings(workbook));
            return file;
        } catch (FileFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new FileFormatException("This file isn't a valid Excel file", e);
        }
    }

    private ParsedTransaction parseRow(ExcelTable.TableRow row, ParsedFile file) {
        //Before its amount is read, because an account without transactions has an empty one
        if ("total".equalsIgnoreCase(row.text("Type"))) throw RowException.skipped("The total isn't a transaction");
        BigDecimal amount = row.requiredDecimal("Amount");
        TransactionType type = toType(row.text("Type"), amount);
        LocalDateTime time = row.dateTime("Time");
        LocalDateTime polishTime = PolishTime.fromUtc(time);
        String ticker = emptyToNull(row.text("Ticker"));
        String instrumentName = emptyToNull(row.text("Instrument"));

        //XTB signs every amount, so the opposite sign means money taken back
        boolean outgoing = switch (type) {
            case BUY, WITHDRAWAL, FEE, TAX -> true;
            default -> false;
        };
        if (amount.signum() != 0 && (amount.signum() < 0) != outgoing) {
            throw RowException.skipped("Corrections aren't supported yet");
        }

        String externalId = row.text("ID");
        if (externalId.isEmpty()) {
            externalId = file.buildId(row.text("Type"), time, ticker, ExcelTable.plain(amount), row.text("Comment"));
        }

        //Amounts are in the account's currency, which the file doesn't name
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                .externalId(externalId)
                .transactionType(type)
                .transactionDate(polishTime.toLocalDate())
                .transactionTime(polishTime.toLocalTime())
                .ticker(ticker)
                .instrumentName(instrumentName != null ? instrumentName : ticker)
                .instrumentType("ETF".equals(row.text("Category")) ? InstrumentType.ETF : null)
                .amount(amount.abs());

        if (type == TransactionType.BUY || type == TransactionType.SELL) {
            if (ticker == null) throw RowException.failed("The trade has no ticker");
            //Quantity and price are only in the comment
            Matcher comment = COMMENT_PATTERN.matcher(row.text("Comment"));
            if (!comment.find()) throw RowException.failed("The comment has no quantity and price");
            transaction.positionId(emptyToNull(row.text("Position ID")))
                    .quantity(new BigDecimal(comment.group(1)))
                    .price(new BigDecimal(comment.group(2)))
                    .priceCurrency(currencyOf(ticker));
        }
        return transaction.build();
    }

    //What "Open Positions" says is held now, to check the import against. Null when it can't be read.
    private List<ParsedFile.ListedHolding> listedHoldings(Workbook workbook) {
        Optional<ExcelTable> table = ExcelTable.findOptional(workbook.getSheet(OPEN_POSITIONS_SHEET),
                "Instrument/Position", "Ticker", "Type", "Volume");
        if (table.isEmpty()) return null;
        List<ParsedFile.ListedHolding> listed = new ArrayList<>();
        try {
            table.get().forEachRow(row -> {
                //Positions are grouped, and a group's own row has a name instead of an ID
                if (!row.text("Instrument/Position").matches("\\d+") || row.text("Ticker").isEmpty()) return;
                //Short positions are CFDs, which TrackIt doesn't import
                if (!row.text("Type").equals("BUY")) return;
                listed.add(new ParsedFile.ListedHolding(row.number(), null, row.text("Ticker"), row.requiredDecimal("Volume")));
            });
        } catch (RowException e) {
            return null;
        }
        return listed;
    }

    private ParsedTransaction parseMovedShares(XtbMovedShares.Position position) {
        BigDecimal quantity = position.quantity();
        if (quantity.signum() <= 0) throw RowException.failed("The shares moved from another broker have no quantity");
        LocalDateTime polishTime = PolishTime.fromUtc(position.openedAt());
        return ParsedTransaction.builder()
                .externalId("position-" + position.id())
                .transactionType(TransactionType.TRANSFER_IN)
                .transactionDate(polishTime.toLocalDate())
                .transactionTime(polishTime.toLocalTime())
                .ticker(position.ticker())
                .instrumentName(position.instrument())
                .instrumentType("ETF".equals(position.category()) ? InstrumentType.ETF : null)
                .positionId(position.id())
                .quantity(quantity)
                .price(position.openPrice())
                .priceCurrency(currencyOf(position.ticker()))
                .amount(position.paid())
                .build();
    }

    private TransactionType toType(String type, BigDecimal amount) {
        //"Free-funds interest" became "Free funds interest"
        return switch (type.toLowerCase().replace('-', ' ')) {
            //Newer exports call them "Stocks/ETF purchase" and "Stocks/ETF sale"
            case "stock purchase", "stocks/etf purchase" -> TransactionType.BUY;
            case "stock sell", "stocks/etf sale" -> TransactionType.SELL;
            case "dividend" -> TransactionType.DIVIDEND;
            case "deposit" -> TransactionType.DEPOSIT;
            case "withdrawal" -> TransactionType.WITHDRAWAL;
            case "withholding tax", "free funds interest tax", "tax iftt" -> TransactionType.TAX;
            case "free funds interest" -> TransactionType.INTEREST;
            case "stamp duty", "sec fee", "commission" -> TransactionType.FEE;
            //To or from another of your accounts: in another currency, or an IKE or IKZE, whose payments come from the
            //regular account and are in both files under the same name
            case "transfer", "ike deposit", "ikze deposit" -> amount.signum() < 0 ? TransactionType.WITHDRAWAL : TransactionType.DEPOSIT;
            case "subaccount transfer" ->
                    throw RowException.skipped("Moves inside the same account don't change it");
            default -> throw RowException.unknown(type);
        };
    }

    //The file doesn't name the price's currency, but the market in the ticker usually gives it away
    //London (.UK) is left unknown, because shares there trade in pence, pounds, dollars and euros
    private String currencyOf(String ticker) {
        return switch (ticker.substring(ticker.lastIndexOf('.') + 1)) {
            case "US" -> "USD";
            case "PL" -> "PLN";
            case "DE", "FR", "NL", "ES", "IT", "PT", "BE", "FI" -> "EUR";
            case "CH" -> "CHF";
            case "CZ" -> "CZK";
            case "DK" -> "DKK";
            case "SE" -> "SEK";
            case "NO" -> "NOK";
            default -> null;
        };
    }

    private String emptyToNull(String text) {
        return text.isEmpty() ? null : text;
    }
}
