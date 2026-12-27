package com.trackit.socialservice.service;

import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** A ZIP file with everything as one JSON file, and each list as a CSV file that opens in a spreadsheet. */
final class DataArchive {

    private static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
    //Tells Excel that the text is UTF-8, or it breaks Polish letters
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private DataArchive() {
    }

    static byte[] of(Map<String, Map<String, List<Map<String, Object>>>> data, Instant at) {
        Map<String, Object> everything = new LinkedHashMap<>();
        everything.put("exportedAt", at.toString());
        everything.putAll(data);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            add(zip, "trackit.json", JSON.writeValueAsBytes(everything));
            for (var part : data.entrySet()) {
                for (var list : part.getValue().entrySet()) {
                    if (list.getValue().isEmpty()) continue;
                    add(zip, part.getKey() + "/" + list.getKey() + ".csv", csv(list.getValue()).getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    static String csv(List<Map<String, Object>> rows) {
        List<String> columns = List.copyOf(rows.getFirst().keySet());
        StringBuilder text = new StringBuilder(BYTE_ORDER_MARK).append(line(columns));
        for (Map<String, Object> row : rows) {
            text.append(line(columns.stream().map(column -> cell(row.get(column))).toList()));
        }
        return text.toString();
    }

    private static String line(List<String> cells) {
        return cells.stream().map(DataArchive::quoted).collect(Collectors.joining(",", "", "\r\n"));
    }

    //A spreadsheet runs text that starts like a formula, and anyone can put such text in a transfer's title. The
    //apostrophe stops that. The JSON file has the text as it is.
    private static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        boolean looksLikeFormula = !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0;
        return looksLikeFormula && !text.matches("-?\\d+(\\.\\d+)?") ? "'" + text : text;
    }

    private static String quoted(String cell) {
        return cell.matches("(?s).*[\",\r\n].*") ? '"' + cell.replace("\"", "\"\"") + '"' : cell;
    }
}
