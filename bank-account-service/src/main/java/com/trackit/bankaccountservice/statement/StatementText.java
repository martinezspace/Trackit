package com.trackit.bankaccountservice.statement;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the banks' files have in common: how text, amounts and account numbers are written. */
final class StatementText {

    static final String UNREADABLE = "A date or an amount in this row can't be read";

    private static final Pattern POLISH_NUMBER = Pattern.compile("(?<!\\d)\\d{26}(?!\\d)");

    private StatementText() {
    }

    //Polish banks write either UTF-8 or the older Windows encoding, and never say which
    static String decode(byte[] file) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
        } catch (CharacterCodingException e) {
            text = new String(file, Charset.forName("windows-1250"));
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    //Quotes in names aren't always escaped, as in "Firma" sp. z o.o., so text may follow a closing quote.
    //Empty lines count, so that a row's number is the one a spreadsheet shows.
    static List<CSVRecord> records(String file, char delimiter) {
        try {
            return CSVFormat.DEFAULT.builder().setDelimiter(delimiter).setIgnoreEmptyLines(false).setTrailingData(true).get()
                    .parse(new StringReader(file)).getRecords();
        } catch (IOException | IllegalStateException | UncheckedIOException e) {
            throw new StatementFormatException("The file can't be read as CSV");
        }
    }

    //PKO and Millennium separate cells with a comma or a tab, whichever the user chose
    static char commaOrTab(String file) {
        return file.lines().findFirst().orElse("").contains("\t") ? '\t' : ',';
    }

    //Where each column is, by its name in small letters. The first one when several share a name.
    static Map<String, Integer> columns(CSVRecord header) {
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) columns.putIfAbsent(header.get(i).strip().toLowerCase(Locale.ROOT), i);
        return columns;
    }

    //A row can be shorter than the header
    static String cell(CSVRecord record, int column) {
        return column < 0 || column >= record.size() ? "" : record.get(column).strip();
    }

    //The line whose first cell is this, whatever comes before it
    static int lineOf(List<CSVRecord> records, String firstCell) {
        for (int i = 0; i < records.size(); i++) {
            if (cell(records.get(i), 0).equalsIgnoreCase(firstCell)) return i;
        }
        throw new StatementFormatException("The file can't be read as CSV");
    }

    static boolean isEmpty(CSVRecord record) {
        return record.stream().allMatch(String::isBlank);
    }

    //Spaces, also non-breaking ones, may group thousands, and the currency may follow
    static BigDecimal amount(String value) {
        return new BigDecimal(value.replaceAll("[\\s\\u00a0\\u202f]|[A-Z]{3}\\s*$", "").replace('\u2212', '-').replace(',', '.'));
    }

    static String text(String value) {
        String trimmed = value.strip().replaceAll("\\s+", " ");
        return trimmed.isEmpty() ? null : trimmed;
    }

    //Polish numbers are written in groups, sometimes with the country first or an apostrophe that keeps
    //a spreadsheet from reading them as a number
    static String accountNumber(String value) {
        String compact = value.replaceAll("[\\s\\u00a0']", "");
        if (compact.isEmpty()) return null;
        if (compact.matches("\\d{26}")) return "PL" + compact;
        return compact.length() > 34 ? compact.substring(0, 34) : compact;
    }

    //Null for one that's partly hidden, as cards' and other banks' numbers sometimes are
    static String wholeNumber(String value) {
        String number = accountNumber(value);
        return number != null && number.matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}") ? number : null;
    }

    //A Polish account number anywhere in a text, null when there is none
    static String polishNumberIn(String value) {
        Matcher number = POLISH_NUMBER.matcher(value.replaceAll("(?<=\\d)[ \\u00a0](?=\\d)", ""));
        return number.find() ? "PL" + number.group() : null;
    }

    //Banks pad the parts of a name or a description with spaces: the shop first, then its town
    static String firstPart(String value) {
        return text(value.strip().split("\\s{2,}")[0]);
    }

    //Most banks list the newest first. Rows of one day keep the order they were posted in.
    static List<StatementRow> oldestFirst(List<StatementRow> rows) {
        boolean newestFirst = rows.size() > 1 && rows.getFirst().bookedOn().isAfter(rows.getLast().bookedOn());
        List<StatementRow> ordered = new ArrayList<>(newestFirst ? rows.reversed() : rows);
        ordered.sort(Comparator.comparing(StatementRow::bookedOn));
        return ordered;
    }
}
