package com.trackit.investmentservice.csv;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Reads a CSV file whose rows aren't all alike, so that columns can't simply be read by name. */
final class CsvFile {

    private CsvFile() {
    }

    //Empty lines count, so that a row's number is the one a spreadsheet shows
    static List<CSVRecord> read(InputStream stream) {
        try {
            String text = decode(stream.readAllBytes());
            CSVFormat format = CSVFormat.DEFAULT.builder().setDelimiter(delimiter(text)).setIgnoreEmptyLines(false)
                    .setTrim(true).setTrailingData(true).get();
            try (CSVParser csv = CSVParser.parse(new StringReader(text), format)) {
                return csv.getRecords();
            }
        } catch (IOException | UncheckedIOException | IllegalStateException e) {
            throw new FileFormatException("This file isn't a valid CSV", e);
        }
    }

    //UTF-8, or the older Windows encoding, which a Polish Excel saves a CSV in
    static String decode(byte[] bytes) {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            text = new String(bytes, Charset.forName("windows-1250"));
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    //A comma, or a semicolon once a Polish Excel has saved the file again
    private static char delimiter(String text) {
        String header = text.lines().findFirst().orElse("");
        return header.chars().filter(each -> each == ';').count() > header.chars().filter(each -> each == ',').count() ? ';' : ',';
    }

    //A row can be shorter than the header
    static String cell(CSVRecord record, int column) {
        return column < 0 || column >= record.size() ? "" : record.get(column);
    }

    static boolean isEmpty(CSVRecord record) {
        return record.stream().allMatch(String::isBlank);
    }
}
