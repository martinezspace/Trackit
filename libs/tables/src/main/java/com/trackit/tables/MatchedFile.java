package com.trackit.tables;

import com.trackit.tables.FileMatchResponseDTO.FileColumnResponseDTO;
import com.trackit.tables.FileMatchResponseDTO.FileRowResponseDTO;
import com.trackit.tables.FileMatchResponseDTO.FileWordResponseDTO;
import com.trackit.tables.MatchRules.Field;
import com.trackit.tables.MatchRules.Holds;
import com.trackit.tables.TableFile.TableSheet;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** A file together with what its columns mean, partly guessed and partly as the user said. */
public final class MatchedFile {

    private static final int EXAMPLES = 3;
    private static final int TOP_ROWS = 12;
    private static final int MOST_WORDS = 40;
    private static final int LONGEST = 80;
    //Enough to tell how a column is written, without reading a long file several times
    private static final int SAMPLE = 500;

    private final TableFile file;
    private final MatchRules rules;
    private final ColumnMatch match;
    private final List<Row> rows;
    private final boolean remembered;

    private MatchedFile(TableFile file, MatchRules rules, ColumnMatch match, boolean remembered) {
        this.file = file;
        this.rules = rules;
        this.match = match;
        this.remembered = remembered;
        this.rows = rowsOf(file.sheets().get(match.sheet()), match.headerRow());
    }

    /**
     * @param asked what the user chose so far. Whatever is missing is guessed.
     * @param saved what was chosen before for a file with the same column names, found by its fingerprint
     */
    public static MatchedFile of(byte[] bytes, ColumnMatch asked, MatchRules rules, Function<String, Optional<ColumnMatch>> saved) {
        TableFile file = TableFile.read(bytes);
        if (asked.sheet() != null && (asked.sheet() < 0 || asked.sheet() >= file.sheets().size())) {
            throw new TableException("The file has no such sheet");
        }
        if (asked.columns() == null && asked.headerRow() == null) {
            List<Integer> sheets = asked.sheet() != null ? List.of(asked.sheet()) : IntStream.range(0, file.sheets().size()).boxed().toList();
            for (int sheet : sheets) {
                for (int header : possibleHeaders(file.sheets().get(sheet).rows())) {
                    Optional<ColumnMatch> before = saved.apply(fingerprint(file.sheets().get(sheet), header));
                    if (before.isEmpty()) continue;
                    ColumnMatch known = before.get();
                    try {
                        return new MatchedFile(file, rules, completed(file, rules, new ColumnMatch(sheet, header, known.columns(),
                                known.words(), known.dateOrder(), known.decimalMark())), true);
                    } catch (TableException e) {
                        //Saved by an older TrackIt that knew other fields, so it's guessed again
                    }
                }
            }
        }
        return new MatchedFile(file, rules, completed(file, rules, asked), false);
    }

    public ColumnMatch match() {
        return match;
    }

    /** The rows below the names of the columns. */
    public List<Row> rows() {
        return rows;
    }

    public String fingerprint() {
        return fingerprint(file.sheets().get(match.sheet()), match.headerRow());
    }

    public boolean has(String field) {
        return match.columns().containsValue(field);
    }

    public Cell cell(Row row, String field) {
        return match.columns().entrySet().stream().filter(each -> each.getValue().equals(field))
                .map(each -> row.cell(each.getKey())).filter(cell -> !cell.isEmpty()).findFirst().orElse(Cell.EMPTY);
    }

    /** Null when empty. Several columns are joined, each once. */
    public String text(Row row, String field) {
        String text = match.columns().entrySet().stream().filter(each -> each.getValue().equals(field))
                .map(each -> row.cell(each.getKey()).text()).filter(value -> !value.isEmpty()).distinct()
                .collect(Collectors.joining(" ")).replaceAll("\\s+", " ");
        return text.isEmpty() ? null : text;
    }

    public BigDecimal number(Row row, String field) {
        return Values.number(cell(row, field), match.decimalMark());
    }

    public LocalDateTime dateTime(Row row, String field) {
        return Values.dateTime(cell(row, field), match.dateOrder());
    }

    public LocalTime time(Row row, String field) {
        return Values.time(cell(row, field));
    }

    /** What the row's word means. Empty when the user hasn't said, or there's no word. */
    public Optional<String> meaning(Row row) {
        String word = text(row, rules.wordField());
        return word == null ? Optional.empty() : Optional.ofNullable(match.words().get(word));
    }

    /** @param missing what still has to be matched before anything can be read */
    public FileMatchResponseDTO toDTO(List<String> missing) {
        TableSheet sheet = file.sheets().get(match.sheet());
        Row header = sheet.rows().stream().filter(row -> row.number() == match.headerRow()).findFirst().orElse(null);
        List<FileColumnResponseDTO> columns = new ArrayList<>();
        for (int i = 0; i < width(rows, header); i++) {
            int column = i;
            List<String> examples = rows.stream().map(row -> row.cell(column).text()).filter(text -> !text.isEmpty())
                    .distinct().limit(EXAMPLES).map(MatchedFile::shortened).toList();
            String name = header == null || header.cell(i).isEmpty() ? null : shortened(header.cell(i).text());
            if (name == null && examples.isEmpty()) continue;
            columns.add(new FileColumnResponseDTO(i, name, examples, match.columns().get(i)));
        }
        List<FileWordResponseDTO> words = wordCounts(rows, match.columns(), rules).entrySet().stream()
                .map(each -> new FileWordResponseDTO(each.getKey(), each.getValue(), match.words().get(each.getKey()))).toList();
        List<FileRowResponseDTO> top = sheet.rows().stream().limit(TOP_ROWS).map(row -> new FileRowResponseDTO(row.number(),
                row.cells().stream().map(Cell::text).filter(text -> !text.isEmpty()).limit(6).map(MatchedFile::shortened).toList())).toList();
        return new FileMatchResponseDTO(file.sheets().stream().map(TableSheet::name).toList(), match.sheet(), top,
                match.headerRow(), columns, words, match.dateOrder(), match.decimalMark(), missing, remembered);
    }

    //Guessing

    private static ColumnMatch completed(TableFile file, MatchRules rules, ColumnMatch asked) {
        int sheet = asked.sheet() != null ? asked.sheet() : guessSheet(file);
        List<Row> all = file.sheets().get(sheet).rows();
        int headerRow = asked.headerRow() != null ? asked.headerRow() : guessHeader(all);
        List<Row> rows = rowsOf(file.sheets().get(sheet), headerRow);
        if (rows.isEmpty()) throw new TableException("There are no rows below the names of the columns");
        List<Row> sample = rows.subList(0, Math.min(SAMPLE, rows.size()));

        Map<Integer, String> columns = asked.columns() != null ? checked(asked.columns(), rules)
                : guessColumns(all.stream().filter(row -> row.number() == headerRow).findFirst().orElse(null), sample, rules);

        Map<String, String> words = new LinkedHashMap<>();
        Map<String, String> chosen = asked.words() == null ? Map.of() : asked.words();
        wordCounts(rows, columns, rules).keySet().forEach(word -> {
            String meaning = chosen.containsKey(word) ? chosen.get(word) : rules.meaningOf(word).orElse(null);
            if (meaning != null && !rules.isMeaning(meaning)) throw new TableException("A word was given a meaning TrackIt doesn't know");
            if (meaning != null) words.put(word, meaning);
        });
        //Kept for later files, although this one doesn't have them
        chosen.forEach((word, meaning) -> {
            if (meaning != null && rules.isMeaning(meaning)) words.putIfAbsent(word, meaning);
        });

        return new ColumnMatch(sheet, headerRow, columns, words,
                asked.dateOrder() != null ? asked.dateOrder() : guessDateOrder(cells(sample, columns, rules.names(Holds.DATE))),
                asked.decimalMark() != null ? asked.decimalMark() : guessDecimalMark(cells(sample, columns, rules.names(Holds.NUMBER))));
    }

    private static Map<Integer, String> checked(Map<Integer, String> columns, MatchRules rules) {
        Map<Integer, String> checked = new TreeMap<>();
        Set<String> used = new HashSet<>();
        columns.forEach((column, name) -> {
            if (name == null) return;
            Field field = rules.field(name).orElseThrow(() -> new TableException("A column was given a meaning TrackIt doesn't know"));
            if (!used.add(name) && !field.repeatable()) throw new TableException("Two columns can't mean the same");
            checked.put(column, name);
        });
        return checked;
    }

    private static int guessSheet(TableFile file) {
        return IntStream.range(0, file.sheets().size()).boxed()
                .max(Comparator.comparingInt((Integer sheet) -> guessHeader(file.sheets().get(sheet).rows()) > 0 ? 1 : 0)
                        .thenComparingInt(sheet -> file.sheets().get(sheet).rows().size())
                        .thenComparing(Comparator.reverseOrder())).orElse(0);
    }

    //Names of columns are only words, and there are more of them than in anything the bank writes above the table
    private static int guessHeader(List<Row> rows) {
        Row best = null;
        for (Row row : rows.subList(0, Math.min(40, rows.size()))) {
            if (row.filled() < 2 || row.cells().stream().anyMatch(cell -> Values.isDate(cell) || Values.isNumber(cell))) continue;
            if (best == null || row.filled() > best.filled()) best = row;
        }
        if (best == null) return 0;
        //One narrower than the rows is a remark above a table without names
        int number = best.number();
        int width = rows.stream().filter(row -> row.number() > number).mapToInt(Row::filled).max().orElse(0);
        return best.filled() * 2 >= width ? number : 0;
    }

    //The user may have pointed at another row than the guessed one
    private static List<Integer> possibleHeaders(List<Row> rows) {
        return IntStream.concat(IntStream.of(guessHeader(rows)), IntStream.concat(rows.stream().limit(TOP_ROWS)
                .mapToInt(Row::number), IntStream.of(0))).distinct().boxed().toList();
    }

    private static Map<Integer, String> guessColumns(Row header, List<Row> rows, MatchRules rules) {
        Map<Integer, String> columns = new TreeMap<>();
        if (header == null) return columns;
        //The exact name decides before a similar one, whatever the order of the columns
        for (boolean exact : new boolean[]{true, false}) {
            for (Field field : rules.fields()) {
                for (String name : field.headers()) {
                    for (int i = 0; i < header.cells().size(); i++) {
                        if (columns.containsKey(i) || columns.containsValue(field.name()) && !field.repeatable()) continue;
                        String text = header.cell(i).text();
                        boolean named = exact ? Words.isOneOf(text, List.of(name)) : Words.hasOneOf(text, List.of(name));
                        if (named && holds(field, rows, i, rules)) columns.put(i, field.name());
                    }
                }
            }
        }
        return columns;
    }

    //Whether the column has what its name promises
    private static boolean holds(Field field, List<Row> rows, int column, MatchRules rules) {
        List<Cell> filled = rows.stream().map(row -> row.cell(column)).filter(cell -> !cell.isEmpty()).toList();
        //Such as a fee nobody paid yet
        if (filled.isEmpty()) return field.holds() == Holds.NUMBER;
        //Only a column with words that say something, because banks also call a description a kind
        if (field.name().equals(rules.wordField())) return filled.stream().anyMatch(cell -> rules.meaningOf(cell.text()).isPresent());
        long right = switch (field.holds()) {
            case DATE -> filled.stream().filter(Values::isDate).count();
            case NUMBER -> filled.stream().filter(Values::isNumber).count();
            case TEXT -> filled.size();
        };
        return right * 2 >= filled.size();
    }

    private static DateOrder guessDateOrder(List<Cell> cells) {
        List<Cell> written = cells.stream().filter(cell -> cell.time() == null).toList();
        //A year in front can only be read one way
        return Arrays.stream(DateOrder.values()).filter(order -> order != DateOrder.YEAR_FIRST)
                .max(Comparator.comparingLong((DateOrder order) -> written.stream().filter(cell -> Values.isDate(cell, order)).count())
                        .thenComparing(Comparator.reverseOrder()))
                .filter(order -> written.isEmpty() || !written.getFirst().text().matches("\\d{4}.*"))
                .orElse(DateOrder.YEAR_FIRST);
    }

    private static DecimalMark guessDecimalMark(List<Cell> cells) {
        List<Cell> written = cells.stream().filter(cell -> cell.number() == null).toList();
        long comma = written.stream().filter(cell -> Values.isNumber(cell, DecimalMark.COMMA)).count();
        long point = written.stream().filter(cell -> Values.isNumber(cell, DecimalMark.POINT)).count();
        return comma > point ? DecimalMark.COMMA : DecimalMark.POINT;
    }

    //Helpers

    private static List<Cell> cells(List<Row> rows, Map<Integer, String> columns, Set<String> fields) {
        return columns.entrySet().stream().filter(each -> fields.contains(each.getValue()))
                .flatMap(each -> rows.stream().map(row -> row.cell(each.getKey()))).filter(cell -> !cell.isEmpty()).toList();
    }

    private static List<Row> rowsOf(TableSheet sheet, int headerRow) {
        return sheet.rows().stream().filter(row -> row.number() > headerRow).toList();
    }

    //The most common first. A column with more different words than this isn't one with kinds.
    private static Map<String, Integer> wordCounts(List<Row> rows, Map<Integer, String> columns, MatchRules rules) {
        Integer column = columns.entrySet().stream().filter(each -> each.getValue().equals(rules.wordField()))
                .map(Map.Entry::getKey).findFirst().orElse(null);
        if (column == null) return Map.of();
        Map<String, Integer> counts = new HashMap<>();
        rows.stream().map(row -> row.cell(column).text().replaceAll("\\s+", " ")).filter(word -> !word.isEmpty())
                .forEach(word -> counts.merge(word, 1, Integer::sum));
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(MOST_WORDS).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }

    private static int width(List<Row> rows, Row header) {
        return Math.max(header == null ? 0 : header.cells().size(), rows.stream().mapToInt(row -> row.cells().size()).max().orElse(0));
    }

    private static String shortened(String text) {
        return text.length() > LONGEST ? text.substring(0, LONGEST - 1) + "…" : text;
    }

    //Files with the same names of columns are read the same way. Without names, by how many columns there are.
    private static String fingerprint(TableSheet sheet, int headerRow) {
        String names = sheet.rows().stream().filter(row -> row.number() == headerRow).findFirst()
                .map(row -> row.cells().stream().map(cell -> Words.plain(cell.text())).collect(Collectors.joining("\u001f")))
                .orElseGet(() -> "no names, " + width(sheet.rows(), null));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(names.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
