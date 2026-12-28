package com.trackit.investmentservice.csv;

import com.trackit.investmentservice.model.IssueKind;
import lombok.Getter;
import lombok.Setter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

//Everything a parser got out of a file: the transactions, and a reason for every row that isn't one
@Getter
public class ParsedFile {

    private static final Logger log = LoggerFactory.getLogger(ParsedFile.class);

    private final List<ParsedTransaction> transactions = new ArrayList<>();
    private final List<RowIssue> issues = new ArrayList<>();
    private final Map<String, Integer> builtIds = new HashMap<>();
    //What the broker lists as held when the file was made. Null when the file doesn't say.
    @Setter
    private List<ListedHolding> listedHoldings;

    public record RowIssue(int rowNumber, IssueKind kind, String reason) {}

    //One position the broker lists as held, in the broker's own ticker. The ISIN is null when the file doesn't say.
    public record ListedHolding(int rowNumber, String isin, String ticker, BigDecimal quantity) {}

    void addRow(int rowNumber, Supplier<ParsedTransaction> parseRow) {
        addRows(rowNumber, () -> List.of(parseRow.get()));
    }

    //For a row that says two things at once, such as money changed into another currency. All of it counts, or none.
    void addRows(int rowNumber, Supplier<List<ParsedTransaction>> parseRow) {
        try {
            parseRow.get().forEach(parsed -> transactions.add(parsed.toBuilder().rowNumber(rowNumber).build()));
        } catch (RowException e) {
            issues.add(new RowIssue(rowNumber, e.getKind(), e.getMessage()));
        } catch (RuntimeException e) {
            //Only the type, because the message can contain the row's contents
            log.warn("Could not read row {}: {}", rowNumber, e.getClass().getSimpleName());
            issues.add(new RowIssue(rowNumber, IssueKind.FAILED, "This row couldn't be read"));
        }
    }

    //A stable ID for rows the broker gives none: the same row always gets the same ID
    //Identical rows in one file are numbered, because two equal payments are two payments
    String buildId(Object... identifyingValues) {
        StringBuilder key = new StringBuilder();
        for (Object value : identifyingValues) {
            key.append(value).append('\u001f');
        }
        String hash = sha256(key.toString()).substring(0, 32);
        return "row-" + hash + "-" + builtIds.merge(hash, 1, Integer::sum);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
