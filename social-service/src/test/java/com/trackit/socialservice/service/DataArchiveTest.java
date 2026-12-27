package com.trackit.socialservice.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

class DataArchiveTest {

    @Test
    void archive_hasEverythingInJson_andACsvFileForEachListWithRows() throws IOException {
        Map<String, List<Map<String, Object>>> banking = new LinkedHashMap<>();
        banking.put("transactions", List.of(row("payee", "Żabka", "amount", "12.5000")));
        banking.put("rules", List.of());

        Map<String, String> files = unzip(DataArchive.of(Map.of("banking", banking), Instant.parse("2026-12-27T19:00:00Z")));

        assertThat(files).containsOnlyKeys("trackit.json", "banking/transactions.csv");
        JsonNode json = JsonMapper.builder().build().readTree(files.get("trackit.json"));
        assertThat(json.get("exportedAt").asString()).isEqualTo("2026-12-27T19:00:00Z");
        assertThat(json.get("banking").get("transactions").get(0).get("payee").asString()).isEqualTo("Żabka");
        assertThat(json.get("banking").get("rules").isEmpty()).isTrue();
        assertThat(files.get("banking/transactions.csv")).isEqualTo("\uFEFFpayee,amount\r\nŻabka,12.5000\r\n");
    }

    @Test
    void csv_quotesWhatWouldBreakARow_andLeavesUnknownEmpty() {
        assertThat(DataArchive.csv(List.of(row("a", "one, \"two\"\nthree", "b", null))))
                .isEqualTo("\uFEFFa,b\r\n\"one, \"\"two\"\"\nthree\",\r\n");
    }

    //Anyone can send a transfer whose title is a formula
    @Test
    void csv_stopsFormulas_butNotNumbers() {
        assertThat(DataArchive.csv(List.of(row("a", "=HYPERLINK(\"x\")", "b", "-12.50"), row("a", "+48 600", "b", "-x"))))
                .isEqualTo("\uFEFFa,b\r\n\"'=HYPERLINK(\"\"x\"\")\",-12.50\r\n'+48 600,'-x\r\n");
    }

    private static Map<String, Object> row(String first, Object one, String second, Object two) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put(first, one);
        row.put(second, two);
        return row;
    }

    private static Map<String, String> unzip(byte[] archive) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                files.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }
}
