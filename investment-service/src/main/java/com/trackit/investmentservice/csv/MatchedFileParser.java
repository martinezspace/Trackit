package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.csv.BrokerFields.Kind;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.tables.MatchedFile;
import com.trackit.tables.Row;
import com.trackit.tables.UnreadableValueException;
import com.trackit.tables.Values;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Turns the rows of a file the user matched the columns of into transactions. */
@Component
public class MatchedFileParser {

    //More than this isn't rounding: a column was matched wrong, or the price is in percent or another currency
    private static final BigDecimal MOST_OFF = new BigDecimal("0.2");
    private static final BigDecimal ALWAYS_FINE = new BigDecimal("5");
    private static final Pattern ETF = Pattern.compile("\\b(ETF|UCITS|ETC)\\b", Pattern.CASE_INSENSITIVE);

    public ParsedFile parse(MatchedFile file, InvestmentAccount account) {
        ParsedFile parsed = new ParsedFile();
        Signs signs = new Signs(isBelowZero(file, BrokerFields.QUANTITY), isBelowZero(file, BrokerFields.AMOUNT));
        for (Row row : file.rows()) parsed.addRow(row.number(), () -> transaction(new Line(file, row), account, signs, parsed));
        return parsed;
    }

    //Whether the file writes sales, or money that leaves, with a minus
    private record Signs(boolean quantities, boolean amounts) {
    }

    private static boolean isBelowZero(MatchedFile file, String field) {
        return file.has(field) && file.rows().stream().anyMatch(row -> {
            try {
                BigDecimal value = file.number(row, field);
                return value != null && value.signum() < 0;
            } catch (UnreadableValueException e) {
                return false;
            }
        });
    }

    private static ParsedTransaction transaction(Line line, InvestmentAccount account, Signs signs, ParsedFile parsed) {
        //Such as a line with the sum of all the others
        if (line.isEmpty(BrokerFields.DATE)) throw RowException.skipped("The row has no date");
        LocalDateTime day = line.day();
        BigDecimal quantity = line.number(BrokerFields.QUANTITY);
        BigDecimal amount = line.number(BrokerFields.AMOUNT);
        TransactionType type = typeOf(line.kind(), quantity, amount, signs);
        boolean trade = type == TransactionType.BUY || type == TransactionType.SELL || type == TransactionType.TRANSFER_IN
                || type == TransactionType.TRANSFER_OUT;

        String currency = line.currency(BrokerFields.CURRENCY, BrokerFields.AMOUNT);
        boolean inPence = "GBX".equals(currency);
        if (inPence) currency = "GBP";
        BigDecimal fee = positive(line.number(BrokerFields.FEE));
        ParsedTransaction.ParsedTransactionBuilder transaction = ParsedTransaction.builder()
                .transactionType(type)
                .transactionDate(day.toLocalDate())
                .transactionTime(line.time(day))
                .currency(currency)
                .fee(fee)
                .tax(positive(line.number(BrokerFields.TAX)));
        if (positive(line.number(BrokerFields.TAX)) != null) transaction.taxCurrency(currency != null ? currency : account.getCurrency());

        Share share = shareOf(line, currency != null ? currency : account.getCurrency());
        transaction.isin(share.isin()).ticker(share.ticker()).instrumentName(share.name())
                .instrumentType(account.getAccountType() == AccountType.PPK ? InstrumentType.FUND
                        : share.name() != null && ETF.matcher(share.name()).find() ? InstrumentType.ETF : InstrumentType.STOCK);

        if (!trade) {
            if (amount == null) throw RowException.failed("The row has no amount");
            if (amount.signum() == 0) throw RowException.skipped("No money moved in this row");
            BigDecimal moved = inPence ? amount.movePointLeft(2) : amount;
            return transaction.amount(moved.abs())
                    .externalId(idOf(line, parsed, day, type, share, moved, null)).build();
        }

        if (share.name() == null && share.isin() == null) throw RowException.failed("The trade doesn't say which share it's of");
        if (quantity == null || quantity.signum() == 0) throw RowException.failed("The trade has no quantity");
        Paid paid = paid(line, type, quantity.abs(), amount == null ? null : inPence ? amount.movePointLeft(2).abs() : amount.abs(),
                fee, currency != null ? currency : account.getCurrency());
        return transaction.quantity(quantity.abs()).price(paid.price()).priceCurrency(paid.priceCurrency()).amount(paid.amount())
                .externalId(idOf(line, parsed, day, type, share, quantity.abs(), paid.price())).build();
    }

    private static TransactionType typeOf(Kind kind, BigDecimal quantity, BigDecimal amount, Signs signs) {
        if (kind == null) kind = quantity != null && quantity.signum() != 0 ? Kind.BUY_OR_SELL : Kind.DEPOSIT_OR_WITHDRAWAL;
        boolean out = amount != null && amount.signum() < 0;
        return switch (kind) {
            case BUY -> TransactionType.BUY;
            case SELL -> TransactionType.SELL;
            case BUY_OR_SELL -> isSale(quantity, amount, signs) ? TransactionType.SELL : TransactionType.BUY;
            case DEPOSIT -> TransactionType.DEPOSIT;
            case WITHDRAWAL -> TransactionType.WITHDRAWAL;
            case DEPOSIT_OR_WITHDRAWAL -> out ? TransactionType.WITHDRAWAL : TransactionType.DEPOSIT;
            case CONVERSION -> out ? TransactionType.CONVERSION_OUT : TransactionType.CONVERSION_IN;
            case FEE -> TransactionType.FEE;
            case TAX -> TransactionType.TAX;
            case TRANSFER_IN -> TransactionType.TRANSFER_IN;
            case TRANSFER_OUT -> TransactionType.TRANSFER_OUT;
            //Interest the user paid is a cost
            case INTEREST -> out ? TransactionType.FEE : TransactionType.INTEREST;
            case DIVIDEND -> {
                if (out) throw RowException.skipped("Corrections aren't supported yet");
                yield TransactionType.DIVIDEND;
            }
            case SKIP -> throw RowException.skipped("You chose to leave out this kind of row");
        };
    }

    private static boolean isSale(BigDecimal quantity, BigDecimal amount, Signs signs) {
        if (quantity != null && quantity.signum() < 0) return true;
        if (signs.quantities() || !signs.amounts()) return false;
        return amount != null && amount.signum() > 0;
    }

    private record Paid(BigDecimal price, String priceCurrency, BigDecimal amount) {
    }

    //What moved on the account includes the fee. Files give either that or the shares' worth, and the numbers tell which.
    private static Paid paid(Line line, TransactionType type, BigDecimal quantity, BigDecimal amount, BigDecimal fee, String currency) {
        BigDecimal price = positive(line.number(BrokerFields.PRICE));
        String priceCurrency = line.currency(BrokerFields.PRICE_CURRENCY, BrokerFields.PRICE);
        if (price != null && "GBX".equals(priceCurrency)) {
            price = price.movePointLeft(2);
            priceCurrency = "GBP";
        }
        BigDecimal cost = fee == null ? BigDecimal.ZERO : type == TransactionType.SELL ? fee.negate() : fee;
        boolean moved = type == TransactionType.TRANSFER_IN || type == TransactionType.TRANSFER_OUT;

        if (price == null) {
            if (amount == null || amount.signum() == 0) throw RowException.failed("The trade has no price");
            return new Paid(amount.subtract(cost).divide(quantity, 8, RoundingMode.HALF_UP), currency, amount);
        }
        BigDecimal worth = quantity.multiply(price);
        boolean sameCurrency = priceCurrency == null || priceCurrency.equals(currency);
        if (amount == null || amount.signum() == 0) {
            if (!sameCurrency) throw RowException.failed("The trade has no amount");
            return new Paid(price, currency, worth.add(moved ? BigDecimal.ZERO : cost).setScale(2, RoundingMode.HALF_UP));
        }
        if (!sameCurrency) return new Paid(price, priceCurrency, amount);

        BigDecimal off = amount.subtract(worth).abs();
        BigDecimal withFee = worth.add(cost);
        if (off.compareTo(ALWAYS_FINE) > 0 && off.compareTo(amount.multiply(MOST_OFF)) > 0
                && amount.subtract(withFee).abs().compareTo(ALWAYS_FINE) > 0) {
            if (priceCurrency != null) throw RowException.failed("The quantity and price don't give the amount");
            //Probably another currency, which the file doesn't name
            return new Paid(price, null, amount);
        }
        boolean withoutFee = cost.signum() != 0 && off.compareTo(amount.subtract(withFee).abs()) < 0;
        return new Paid(price, currency, withoutFee ? amount.add(cost) : amount);
    }

    private record Share(String isin, String ticker, String name) {
    }

    private static Share shareOf(Line line, String currency) {
        String isin = line.text(BrokerFields.ISIN);
        isin = isin == null ? null : isin.toUpperCase(Locale.ROOT);
        String ticker = shortened(line.text(BrokerFields.TICKER), 50);
        String name = shortened(line.text(BrokerFields.NAME), 255);
        //Instruments are shared by everyone, so something that only looks like an ISIN mustn't become one
        if (isin != null && !Isin.isValid(isin)) {
            if (ticker == null && name == null) throw RowException.failed("The ISIN isn't one");
            isin = null;
        }
        if (isin == null && "PLN".equals(currency)) {
            WarsawNames.Share listed = name == null ? null : WarsawNames.of(name);
            if (listed == null && ticker != null) listed = WarsawNames.of(ticker);
            if (listed != null) return new Share(listed.isin(), listed.ticker(), name != null ? name : ticker);
        }
        return new Share(isin, ticker, name != null ? name : ticker);
    }

    //What the row is about, and not what it cost, so that matching another column as the fee doesn't import all of it again
    private static String idOf(Line line, ParsedFile parsed, LocalDateTime day, TransactionType type, Share share,
                               BigDecimal value, BigDecimal price) {
        String id = line.text(BrokerFields.ID);
        if (id != null) return parsed.buildId("id", id, type, ExcelTable.plain(value));
        String about = share.isin() != null ? share.isin() : share.ticker() != null ? share.ticker() : share.name();
        return parsed.buildId(day.toLocalDate(), type, about, ExcelTable.plain(value), price == null ? null : ExcelTable.plain(price));
    }

    private static BigDecimal positive(BigDecimal value) {
        return value == null || value.signum() == 0 ? null : value.abs();
    }

    private static String shortened(String text, int length) {
        return text == null || text.length() <= length ? text : text.substring(0, length);
    }

    /** One row, with a reason the user can read when something in it can't be. */
    private record Line(MatchedFile file, Row row) {

        boolean isEmpty(String field) {
            return file.cell(row, field).isEmpty();
        }

        String text(String field) {
            return file.text(row, field);
        }

        BigDecimal number(String field) {
            return read(() -> file.number(row, field), "A number in this row can't be read");
        }

        LocalDateTime day() {
            return read(() -> file.dateTime(row, BrokerFields.DATE), "The date in this row can't be read");
        }

        //From a column of its own, or together with the day. Null when the file has none.
        LocalTime time(LocalDateTime day) {
            if (!isEmpty(BrokerFields.TIME)) return read(() -> file.time(row, BrokerFields.TIME), "The time in this row can't be read");
            return Values.hasTime(file.cell(row, BrokerFields.DATE)) ? day.toLocalTime() : null;
        }

        //In its own column, or next to the number
        String currency(String field, String number) {
            String own = Values.currency(file.cell(row, field));
            return own != null ? own : Values.currency(file.cell(row, number));
        }

        //Null when the file has no such column
        Kind kind() {
            if (!file.has(BrokerFields.KIND)) return null;
            if (isEmpty(BrokerFields.KIND)) throw RowException.failed("The row doesn't say what kind it is");
            return file.meaning(row).map(Kind::valueOf).orElseThrow(RowException::unknown);
        }

        private static <T> T read(Supplier<T> value, String reason) {
            try {
                return value.get();
            } catch (UnreadableValueException e) {
                throw RowException.failed(reason);
            }
        }
    }
}
