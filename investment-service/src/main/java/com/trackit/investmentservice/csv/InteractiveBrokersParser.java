package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.TransactionType;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interactive Brokers' activity statement as CSV. It's many tables in one file: each row starts with its section and
 * whether it's a header, data or a total, and a section can have several headers. Only sections that moved money are
 * imported. The others are summaries of the same.
 */
@Component
public class InteractiveBrokersParser implements CsvParser {

    //New York time, also for exchanges elsewhere
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd, HH:mm:ss");
    //"AAPL(US0378331005) Cash Dividend USD 0.24 per Share (Ordinary Dividend)"
    private static final Pattern SHARE = Pattern.compile("^([^()]+?) ?\\(([A-Z]{2}[A-Z0-9]{9}\\d)\\)");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    private static final Set<String> MONEY = Set.of("Dividends", "Withholding Tax", "Interest", "Fees", "Deposits & Withdrawals",
            "Transaction Fees", "CYEP/Broker Fees", "Broker Fees");

    private record Row(int number, String section, Map<String, Integer> columns, CSVRecord cells) {
        String text(String column) {
            return CsvFile.cell(cells, columns.getOrDefault(column, -1));
        }

        boolean has(String column) {
            return columns.containsKey(column);
        }

        BigDecimal number(String column) {
            String text = text(column).replace(",", "");
            if (text.isEmpty() || text.equals("--")) return BigDecimal.ZERO;
            try {
                return new BigDecimal(text);
            } catch (NumberFormatException e) {
                throw RowException.failed("'" + column + "' isn't a number");
            }
        }

        String currency() {
            String currency = text("Currency");
            if (!CURRENCY.matcher(currency).matches()) throw RowException.failed("The row has no currency");
            return currency;
        }

        //Its name differs between sections
        String date() {
            for (String column : List.of("Date/Time", "Date", "Settle Date")) {
                if (!text(column).isEmpty()) return text(column);
            }
            return "";
        }
    }

    private record Share(String isin, String name, InstrumentType type) {
    }

    @Override
    public ParsedFile parse(InputStream fileStream) {
        List<Row> rows = rows(CsvFile.read(fileStream));
        Map<String, Share> shares = shares(rows);
        String baseCurrency = rows.stream().filter(row -> row.section().equals("Account Information") && row.text("Field Name").equals("Base Currency"))
                .map(row -> row.text("Field Value")).findFirst().orElse(null);
        Set<Integer> takenBack = takenBack(rows);
        //A statement with details has each order's parts too, which would count twice
        boolean hasOrders = rows.stream().anyMatch(row -> row.section().equals("Trades") && row.text("DataDiscriminator").equals("Order"));

        ParsedFile file = new ParsedFile();
        for (Row row : rows) {
            switch (row.section()) {
                case "Trades" -> {
                    String detail = row.text("DataDiscriminator");
                    if (detail.equals(hasOrders ? "Order" : "Trade")) {
                        file.addRows(row.number(), () -> trade(row, shares, baseCurrency, file));
                    }
                }
                case "Corporate Actions" -> file.addRow(row.number(), () -> {
                    throw RowException.skipped(CompanyChange.REASON);
                });
                case "Transfers" -> file.addRow(row.number(), () -> {
                    throw RowException.skipped("Moving shares from another broker isn't supported yet");
                });
                default -> {
                    if (MONEY.contains(row.section())) {
                        file.addRow(row.number(), () -> {
                            if (takenBack.contains(row.number())) throw RowException.skipped(TakenBack.REASON);
                            return money(row, shares, file);
                        });
                    } else if (row.has("Amount") && (row.has("Date") || row.has("Settle Date"))) {
                        //Money that moved in a section TrackIt doesn't know
                        file.addRow(row.number(), () -> {
                            throw RowException.unknown(row.section());
                        });
                    }
                }
            }
        }
        file.setListedHoldings(listedHoldings(rows, shares));
        return file;
    }

    //The rows with data, each with the columns of the header above it
    private static List<Row> rows(List<CSVRecord> records) {
        if (records.stream().limit(5).noneMatch(record -> CsvFile.cell(record, 0).equals("Statement") && CsvFile.cell(record, 1).equals("Header"))) {
            throw new FileFormatException("This doesn't look like an activity statement from Interactive Brokers. "
                    + "Download it as CSV and in English");
        }
        List<Row> rows = new ArrayList<>();
        Map<String, Integer> columns = Map.of();
        for (int i = 0; i < records.size(); i++) {
            CSVRecord record = records.get(i);
            String kind = CsvFile.cell(record, 1);
            if (kind.equals("Header")) {
                columns = new HashMap<>();
                for (int column = 2; column < record.size(); column++) columns.putIfAbsent(record.get(column), column);
            } else if (kind.equals("Data") && !isTotal(record)) {
                rows.add(new Row(i + 1, record.get(0), columns, record));
            }
        }
        return rows;
    }

    //Some sections mark their totals as data: "Dividends,Data,Total,,,65", "Total in PLN"
    private static boolean isTotal(CSVRecord record) {
        return CsvFile.cell(record, 2).startsWith("Total") || CsvFile.cell(record, 3).startsWith("Total");
    }

    //Trades only have a symbol. What it stands for is in a section near the end, where one share can have several
    //symbols: "FRC, FRCB".
    private static Map<String, Share> shares(List<Row> rows) {
        Map<String, Share> shares = new HashMap<>();
        for (Row row : rows) {
            if (!row.section().equals("Financial Instrument Information") || !row.text("Asset Category").equals("Stocks")) continue;
            String isin = row.text("Security ID");
            Share share = new Share(isin.matches("[A-Z]{2}[A-Z0-9]{9}\\d") ? isin : null, row.text("Description"),
                    row.text("Type").equals("ETF") ? InstrumentType.ETF : null);
            for (String symbol : row.text("Symbol").split(",")) shares.putIfAbsent(symbol.strip(), share);
        }
        return shares;
    }

    private static List<ParsedFile.ListedHolding> listedHoldings(List<Row> rows, Map<String, Share> shares) {
        List<Row> open = rows.stream().filter(row -> row.section().equals("Open Positions")).toList();
        if (open.isEmpty()) return null;
        List<ParsedFile.ListedHolding> listed = new ArrayList<>();
        for (Row row : open) {
            if (!row.text("DataDiscriminator").equals("Summary") || !row.text("Asset Category").equals("Stocks")) continue;
            String symbol = row.text("Symbol");
            Share share = shares.get(symbol);
            try {
                listed.add(new ParsedFile.ListedHolding(row.number(), share == null ? null : share.isin(), symbol, row.number("Quantity")));
            } catch (RowException e) {
                return null;
            }
        }
        return listed;
    }

    private List<ParsedTransaction> trade(Row row, Map<String, Share> shares, String baseCurrency, ParsedFile file) {
        String category = row.text("Asset Category");
        if (category.equals("Forex")) return conversion(row, baseCurrency, file);
        if (!category.equals("Stocks")) throw RowException.skipped("'" + category + "' isn't supported yet");

        String symbol = row.text("Symbol");
        BigDecimal quantity = row.number("Quantity");
        BigDecimal price = row.number("T. Price");
        if (symbol.isEmpty()) throw RowException.failed("The trade has no name");
        if (quantity.signum() == 0) throw RowException.failed("The trade has no quantity or price");
        BigDecimal commission = row.number("Comm/Fee");
        //Negative for a purchase, as the commission is, so together they are what moved on the account
        BigDecimal proceeds = row.number("Proceeds");
        if (proceeds.signum() == 0) proceeds = quantity.negate().multiply(price).setScale(2, RoundingMode.HALF_UP);
        String currency = row.currency();
        Share share = shares.get(symbol);
        return List.of(at(row).externalId(id(row, file, symbol, row.text("Quantity"), row.text("T. Price"), row.text("Proceeds"), row.text("Comm/Fee")))
                .transactionType(quantity.signum() > 0 ? TransactionType.BUY : TransactionType.SELL)
                .isin(share == null ? null : share.isin())
                .ticker(symbol)
                .instrumentName(share == null || share.name().isEmpty() ? symbol : share.name())
                .instrumentType(share == null ? null : share.type())
                .quantity(quantity.abs())
                .price(price)
                .priceCurrency(currency)
                .amount(proceeds.add(commission).abs())
                .currency(currency)
                .fee(commission.signum() < 0 ? commission.negate() : null)
                .build());
    }

    //"EUR.USD": a quantity of the first, paid for or sold in the second. The commission is in the account's currency.
    private List<ParsedTransaction> conversion(Row row, String baseCurrency, ParsedFile file) {
        String[] pair = row.text("Symbol").split("\\.");
        BigDecimal quantity = row.number("Quantity");
        BigDecimal proceeds = row.number("Proceeds");
        if (pair.length != 2 || quantity.signum() == 0 || proceeds.signum() == 0) {
            throw RowException.failed("The currency conversion doesn't say what was exchanged");
        }
        boolean bought = quantity.signum() > 0;
        String id = id(row, file, row.text("Symbol"), row.text("Quantity"), row.text("Proceeds"));
        List<ParsedTransaction> sides = new ArrayList<>();
        sides.add(at(row).externalId(id).transactionType(TransactionType.CONVERSION_OUT)
                .amount(bought ? proceeds.abs() : quantity.abs()).currency(bought ? pair[1] : pair[0]).build());
        sides.add(at(row).externalId(id + "-to").transactionType(TransactionType.CONVERSION_IN)
                .amount(bought ? quantity.abs() : proceeds.abs()).currency(bought ? pair[0] : pair[1]).build());

        //"Comm in PLN", or plain "Comm/Fee" in some statements
        String column = row.columns().keySet().stream().filter(name -> name.startsWith("Comm in ")).findFirst().orElse("Comm/Fee");
        BigDecimal commission = row.number(column);
        String currency = column.startsWith("Comm in ") ? column.substring("Comm in ".length()) : baseCurrency;
        if (commission.signum() < 0) {
            sides.add(at(row).externalId(id + "-fee").transactionType(TransactionType.FEE)
                    .amount(commission.negate()).currency(currency == null ? row.currency() : currency).build());
        }
        return sides;
    }

    private static Set<Integer> takenBack(List<Row> rows) {
        List<TakenBack.Entry> entries = new ArrayList<>();
        for (Row row : rows) {
            if (!MONEY.contains(row.section()) || row.section().startsWith("Deposits")) continue;
            Matcher share = SHARE.matcher(row.text("Description"));
            try {
                entries.add(new TakenBack.Entry(row.number(), String.join("|", row.section(), row.text("Currency"),
                        share.find() ? share.group(2) : row.text("Symbol")), row.number("Amount")));
            } catch (RowException e) {
                //It's reported when the row itself is read
            }
        }
        return TakenBack.rows(entries);
    }

    private ParsedTransaction money(Row row, Map<String, Share> shares, ParsedFile file) {
        BigDecimal amount = row.number("Amount");
        if (amount.signum() == 0) throw RowException.skipped("No money moved, so it changes nothing");
        boolean out = amount.signum() < 0;
        TransactionType type = switch (row.section()) {
            case "Dividends" -> usually(!out, TransactionType.DIVIDEND);
            case "Withholding Tax" -> usually(out, TransactionType.TAX);
            case "Fees", "Transaction Fees" -> usually(out, TransactionType.FEE);
            case "Deposits & Withdrawals" -> out ? TransactionType.WITHDRAWAL : TransactionType.DEPOSIT;
            //Interest on borrowed money is a cost, and lending shares out brings some in under "Broker Fees"
            default -> out ? TransactionType.FEE : TransactionType.INTEREST;
        };
        String description = row.text("Description");
        Matcher named = SHARE.matcher(description);
        String symbol = named.find() ? named.group(1).strip() : row.text("Symbol");
        String isin = named.hasMatch() ? named.group(2) : null;
        Share share = shares.get(symbol);
        if (isin == null && share != null) isin = share.isin();
        return at(row).externalId(id(row, file, row.section(), description, symbol, row.text("Amount")))
                .transactionType(type)
                .isin(isin)
                .ticker(symbol.isEmpty() ? null : symbol)
                .instrumentName(symbol.isEmpty() ? null : share == null || share.name().isEmpty() ? symbol : share.name())
                .instrumentType(share == null ? null : share.type())
                .amount(amount.abs())
                .currency(row.currency())
                .build();
    }

    private static TransactionType usually(boolean asUsual, TransactionType type) {
        if (!asUsual) throw RowException.skipped("Corrections aren't supported yet");
        return type;
    }

    //The statement has no numbers of its own for what's in it
    private static String id(Row row, ParsedFile file, String... values) {
        List<Object> all = new ArrayList<>(List.of(row.date(), row.text("Currency")));
        all.addAll(List.of(values));
        return file.buildId(all.toArray());
    }

    private static ParsedTransaction.ParsedTransactionBuilder at(Row row) {
        String text = row.date();
        try {
            if (text.length() == 10) return ParsedTransaction.builder().transactionDate(LocalDate.parse(text));
            LocalDateTime time = LocalDateTime.parse(text, TIME).atZone(NEW_YORK).withZoneSameInstant(POLAND).toLocalDateTime();
            return ParsedTransaction.builder().transactionDate(time.toLocalDate()).transactionTime(time.toLocalTime());
        } catch (DateTimeParseException e) {
            throw RowException.failed("The time isn't a date");
        }
    }
}
