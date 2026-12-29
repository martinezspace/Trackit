package com.trackit.investmentservice.bonds;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Name;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MinistryClientTest {

    private static final String FILE = "https://dane.test/media/resources/20261211/bonds.xls";

    private MockRestServiceServer server;
    private MinistryClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new MinistryClient(builder, "https://dane.test/1.4");
    }

    @Test
    void findFile_returnsTheSpreadsheet() {
        answer("""
                {"data": [{"attributes": {"title": "Opis", "link": "https://dane.test/media/readme.pdf"}},
                          {"attributes": {"title": "Sprzedaż", "link": "%s"}}]}
                """.formatted(FILE));

        assertThat(client.findFile()).contains(FILE);
    }

    @Test
    void findFile_neverLeadsToAnotherServer() {
        answer("""
                {"data": [{"attributes": {"link": "https://somewhere.test/bonds.xls"}}]}
                """);

        assertThat(client.findFile()).isEmpty();
    }

    @Test
    void load_readsEverySeries_withTheRatesKnownSoFar() throws IOException {
        file(workbook("Seria"));

        Map<String, BondSeries> series = client.load(FILE).stream().collect(Collectors.toMap(BondSeries::series, each -> each));

        assertThat(series).hasSize(BondKind.values().length);
        BondSeries edo = series.get("EDO1230");
        assertThat(edo.isin()).isEqualTo("PL0000113262");
        assertThat(edo.margin()).isEqualByComparingTo("0.01");
        assertThat(edo.exchangePrice()).isEqualByComparingTo("99.90");
        assertThat(edo.rates()).containsExactly(new BigDecimal("0.017000"), new BigDecimal("0.078000"));
        assertThat(edo.interest()).isNull();
        assertThat(series.get("COI1230").isin()).as("a mistake in the file").isNull();
        BondSeries ots = series.get("OTS1230");
        assertThat(ots.interest()).isEqualByComparingTo("0.49");
        assertThat(ots.margin()).isNull();
        assertThat(series.get("ROS1230").exchangePrice()).as("a dash").isNull();
    }

    @Test
    void load_fails_whenAColumnIsMissing() throws IOException {
        file(workbook("Wykup"));

        assertThatThrownBy(() -> client.load(FILE)).isInstanceOf(IOException.class).hasMessage("No column Seria");
    }

    private void answer(String json) {
        server.expect(requestTo("https://dane.test/1.4/datasets/805/resources"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private void file(byte[] content) {
        server.expect(requestTo(FILE)).andRespond(withSuccess(content, MediaType.APPLICATION_OCTET_STREAM));
    }

    //Laid out as the real one: headings are formulas naming a text, and the rates are under one, with the periods below it
    private static byte[] workbook(String firstColumn) throws IOException {
        try (HSSFWorkbook workbook = new HSSFWorkbook(); ByteArrayOutputStream file = new ByteArrayOutputStream()) {
            workbook.createSheet("Dictionary");
            for (String text : List.of("Seria", "ISIN", "Wykup", "CenaEmisyjna", "switch_price", "Sprzedaz", "Oprocentowanie",
                    "Odsetki", "Marża", "FirstYear", "SecondYear", "ThirdYear")) {
                Name name = workbook.createName();
                name.setNameName(text);
                name.setRefersToFormula("Dictionary!$A$1");
            }
            for (BondKind kind : BondKind.values()) {
                boolean fixed = kind.basedOn() == BondKind.BasedOn.FIXED;
                Sheet sheet = workbook.createSheet(kind.name());
                headings(sheet, 0, firstColumn, "ISIN", "Wykup", "CenaEmisyjna", "switch_price", "Sprzedaz&\" (mln zł)\"",
                        "Oprocentowanie", null, null, "Odsetki&\" (zł)\"", fixed ? null : "Marża");
                headings(sheet, 1, null, null, null, null, null, null, "FirstYear", "SecondYear", "ThirdYear");
                row(sheet, 2, kind + "1230", kind == BondKind.COI ? "PL0000" : "\u00A0PL0000113262", "od dnia zakupu", 100, kind == BondKind.ROS ? "-" : 99.9, 168.9782,
                        0.017, fixed ? null : 0.078, null, 0.49, fixed ? null : 0.01);
            }
            workbook.write(file);
            return file.toByteArray();
        }
    }

    private static void headings(Sheet sheet, int number, String... formulas) {
        Row row = sheet.createRow(number);
        for (int i = 0; i < formulas.length; i++) {
            if (formulas[i] != null) row.createCell(i).setCellFormula(formulas[i]);
        }
    }

    private static void row(Sheet sheet, int number, Object... values) {
        Row row = sheet.createRow(number);
        for (int i = 0; i < values.length; i++) {
            if (values[i] instanceof Number value) row.createCell(i).setCellValue(value.doubleValue());
            else if (values[i] != null) row.createCell(i).setCellValue(values[i].toString());
        }
    }
}
