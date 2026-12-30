package com.trackit.tables;

import com.trackit.tables.FileMatchResponseDTO.FileColumnResponseDTO;
import com.trackit.tables.FileMatchResponseDTO.FileWordResponseDTO;
import com.trackit.tables.MatchRules.Field;
import com.trackit.tables.MatchRules.Meaning;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

class MatchedFileTest {

    private static final MatchRules RULES = new MatchRules(List.of(
            Field.date("DATE", "date", "data"),
            Field.text("KIND", "type", "typ"),
            Field.number("AMOUNT", "amount", "kwota"),
            Field.texts("TEXT", "description", "opis", "tytuł")), "KIND",
            List.of(Meaning.of("BUY", "buy", "kupno"), Meaning.of("SELL", "sell", "sprzedaż")));
    private static final Function<String, Optional<ColumnMatch>> NONE = fingerprint -> Optional.empty();

    private static final String POLISH = """
            Biuro Maklerskie;;;
            Wyciąg za;styczeń;;

            Data operacji;Typ;Kwota;Opis
            31.01.2026;Kupno;1 234,50;Akcje
            30.01.2026;Sprzedaż;12,00;Akcje
            29.01.2026;Kupno;1,00;"Ob;ligacje"
            28.01.2026;Bonus;2,00;
            """;

    @Test
    void of_guessesEverything_fromAPolishFileWithDetailsAboveTheTable() {
        MatchedFile file = of(POLISH, ColumnMatch.NOTHING);

        assertThat(file.match()).isEqualTo(new ColumnMatch(0, 4, Map.of(0, "DATE", 1, "KIND", 2, "AMOUNT", 3, "TEXT"),
                Map.of("Kupno", "BUY", "Sprzedaż", "SELL"), DateOrder.DAY_FIRST, DecimalMark.COMMA));
        assertThat(file.rows()).extracting(Row::number).containsExactly(5, 6, 7, 8);
        Row first = file.rows().getFirst();
        assertThat(file.number(first, "AMOUNT")).isEqualByComparingTo("1234.50");
        assertThat(file.dateTime(first, "DATE").toLocalDate()).isEqualTo("2026-01-31");
        assertThat(file.meaning(first)).contains("BUY");
        assertThat(file.meaning(file.rows().get(3))).isEmpty();
        assertThat(file.text(file.rows().get(2), "TEXT")).isEqualTo("Ob;ligacje");
        assertThat(file.text(file.rows().get(3), "TEXT")).isNull();
    }

    @Test
    void of_readsTheOlderWindowsEncoding() {
        MatchedFile file = MatchedFile.of(POLISH.getBytes(Charset.forName("windows-1250")), ColumnMatch.NOTHING, RULES, NONE);

        assertThat(file.match().words()).containsEntry("Sprzedaż", "SELL");
    }

    @Test
    void of_guessesFromAnAmericanFile() {
        MatchedFile file = of("Type,Trade Date,Net Amount,Settle Date\nBuy,1/31/2026,\"1,234.50\",2/2/2026\nSell,1/5/2026,12.00,1/7/2026\n",
                ColumnMatch.NOTHING);

        assertThat(file.match().columns()).containsExactlyInAnyOrderEntriesOf(Map.of(0, "KIND", 1, "DATE", 2, "AMOUNT"));
        assertThat(file.match().dateOrder()).isEqualTo(DateOrder.MONTH_FIRST);
        assertThat(file.match().decimalMark()).isEqualTo(DecimalMark.POINT);
    }

    @Test
    void of_keepsWhatTheUserChose_andGuessesTheRest() {
        MatchedFile file = of(POLISH, new ColumnMatch(0, 4, Map.of(0, "DATE", 1, "KIND", 3, "AMOUNT"),
                Map.of("Kupno", "SELL", "Bonus", "BUY"), DateOrder.MONTH_FIRST, null));

        assertThat(file.match().columns()).containsEntry(3, "AMOUNT").doesNotContainKey(2);
        assertThat(file.match().words()).isEqualTo(Map.of("Kupno", "SELL", "Bonus", "BUY", "Sprzedaż", "SELL"));
        assertThat(file.match().dateOrder()).isEqualTo(DateOrder.MONTH_FIRST);
    }

    @Test
    void of_doesntTakeAColumnByItsName_whenItHoldsSomethingElse() {
        MatchedFile file = of("Data,Typ,Kwota\nx,Przelew,abc\ny,Przelew,def\n", ColumnMatch.NOTHING);

        //No day, no amount, and no word that says anything
        assertThat(file.match().columns()).isEmpty();
    }

    @Test
    void of_readsAFileWithoutNamesOfColumns() {
        MatchedFile file = of("31.01.2026;Kupno;5,00\n30.01.2026;Kupno;6,00\n", ColumnMatch.NOTHING);

        assertThat(file.match().headerRow()).isZero();
        assertThat(file.rows()).hasSize(2);
        assertThat(file.toDTO(List.of()).columns()).extracting(FileColumnResponseDTO::name).containsOnlyNulls();
    }

    @Test
    void of_remembersAFileWithTheSameNamesOfColumns_alsoBelowAnotherRow() {
        Map<String, ColumnMatch> saved = new HashMap<>();
        MatchedFile first = of(POLISH, new ColumnMatch(0, 4, Map.of(0, "DATE", 2, "AMOUNT"), Map.of(), DateOrder.DAY_FIRST, DecimalMark.COMMA));
        saved.put(first.fingerprint(), first.match());

        String later = "Data operacji;Typ;Kwota;Opis\n01.02.2026;Kupno;7,00;Akcje\n";
        MatchedFile second = MatchedFile.of(later.getBytes(StandardCharsets.UTF_8), ColumnMatch.NOTHING, RULES,
                fingerprint -> Optional.ofNullable(saved.get(fingerprint)));

        assertThat(second.match().columns()).isEqualTo(Map.of(0, "DATE", 2, "AMOUNT"));
        assertThat(second.match().headerRow()).isEqualTo(1);
        assertThat(second.toDTO(List.of()).remembered()).isTrue();
        assertThat(first.toDTO(List.of()).remembered()).isFalse();
    }

    @Test
    void of_readsNumbersAndDaysOfAnExcelFile_onTheSheetWithTheTable() throws IOException {
        byte[] excel;
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.createSheet("Empty");
            workbook.createSheet("About").createRow(0).createCell(0).setCellValue("My broker");
            Sheet sheet = workbook.createSheet("Trades");
            CellStyle day = workbook.createCellStyle();
            day.setDataFormat(workbook.createDataFormat().getFormat("dd.mm.yyyy"));
            org.apache.poi.ss.usermodel.Row names = sheet.createRow(2);
            names.createCell(0).setCellValue("Date");
            names.createCell(1).setCellValue("Amount");
            for (int i = 0; i < 3; i++) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(3 + i);
                row.createCell(0).setCellValue(LocalDate.of(2026, 1, 1 + i));
                row.getCell(0).setCellStyle(day);
                row.createCell(1).setCellValue(1.25 + i);
            }
            workbook.write(out);
            excel = out.toByteArray();
        }
        MatchedFile file = MatchedFile.of(excel, ColumnMatch.NOTHING, RULES, NONE);

        assertThat(file.toDTO(List.of()).sheets()).containsExactly("About", "Trades");
        assertThat(file.match().sheet()).isEqualTo(1);
        assertThat(file.rows().getFirst().number()).isEqualTo(4);
        assertThat(file.number(file.rows().getFirst(), "AMOUNT")).isEqualByComparingTo("1.25");
        assertThat(file.dateTime(file.rows().getFirst(), "DATE").toLocalDate()).isEqualTo("2026-01-01");
    }

    @Test
    void toDTO_showsExamplesAndHowOftenEachWordIsThere() {
        FileMatchResponseDTO shown = of(POLISH, ColumnMatch.NOTHING).toDTO(List.of("CURRENCY"));

        assertThat(shown.columns().getFirst()).isEqualTo(new FileColumnResponseDTO(0, "Data operacji",
                List.of("31.01.2026", "30.01.2026", "29.01.2026"), "DATE"));
        assertThat(shown.words()).extracting(FileWordResponseDTO::word, FileWordResponseDTO::count, FileWordResponseDTO::meaning)
                .containsExactly(tuple("Kupno", 2, "BUY"), tuple("Bonus", 1, null), tuple("Sprzedaż", 1, "SELL"));
        assertThat(shown.topRows().getFirst().cells()).containsExactly("Biuro Maklerskie");
        assertThat(shown.missing()).containsExactly("CURRENCY");
    }

    @Test
    void of_refusesWhatCantBeUsed() {
        assertThatThrownBy(() -> of(POLISH, new ColumnMatch(0, 4, Map.of(0, "DATE", 1, "DATE"), null, null, null)))
                .hasMessage("Two columns can't mean the same");
        assertThatThrownBy(() -> of(POLISH, new ColumnMatch(0, 4, Map.of(0, "NOPE"), null, null, null))).isInstanceOf(TableException.class);
        assertThatThrownBy(() -> of(POLISH, new ColumnMatch(3, null, null, null, null, null))).isInstanceOf(TableException.class);
        assertThatThrownBy(() -> of(POLISH, new ColumnMatch(0, 8, null, null, null, null)))
                .hasMessage("There are no rows below the names of the columns");
        assertThatThrownBy(() -> of("", ColumnMatch.NOTHING)).hasMessage("The file is empty");
        assertThatThrownBy(() -> of("PK\u0003\u0004 not a workbook", ColumnMatch.NOTHING)).hasMessage(TableFile.UNREADABLE);
    }

    private static MatchedFile of(String text, ColumnMatch asked) {
        return MatchedFile.of(text.getBytes(StandardCharsets.UTF_8), asked, RULES, NONE);
    }
}
