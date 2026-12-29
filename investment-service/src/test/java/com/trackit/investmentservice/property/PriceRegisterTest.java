package com.trackit.investmentservice.property;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PriceRegisterTest {

    private static final Place HERE = new Place("Zmyślona 1", new BigDecimal("486993.22"), new BigDecimal("637005.05"));
    private static final LocalDate SINCE = LocalDate.of(2023, 12, 29);
    //As the register answers now and then, with status 200
    private static final String BROKEN = "<HTML><HEAD><TITLE>MapServer Message</TITLE></HEAD><BODY BGCOLOR=\"#FFFFFF\">Failed to open</BODY></HTML>";

    private MockRestServiceServer server;
    private PriceRegister register;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        register = new PriceRegister(builder, "https://register.test/rcn");
    }

    @Test
    void findSales_readsFlatsSoldOnTheOpenMarket_untilAnEmptyPage() {
        answer(row(1, "LOK_CENA_BRUTTO=400000", "LOK_POW_UZYT=40.5", "DOK_OZNACZENIE=1/2026"),
                row(2, "LOK_CENA_BRUTTO=500000", "TRAN_RODZAJ_TRANS=sprzedazZBonifikata", "DOK_OZNACZENIE=2/2026"),
                row(3, "LOK_CENA_BRUTTO=500000", "LOK_FUNKCJA=garaz", "DOK_OZNACZENIE=3/2026"),
                row(4, "LOK_CENA_BRUTTO=500000", "NIER_UDZIAL=1/2", "DOK_OZNACZENIE=4/2026"),
                row(5, "LOK_CENA_BRUTTO=500000", "TRAN_RODZAJ_RYNKU=rynekPierwotny", "DOK_OZNACZENIE=5/2026"),
                row(6, "LOK_CENA_BRUTTO=1", "DOK_OZNACZENIE=6/2026"),
                row(7, "LOK_CENA_BRUTTO=500000", "LOK_POW_UZYT=unknown", "DOK_OZNACZENIE=7/2026"));
        answer(row(1, "LOK_CENA_BRUTTO=400000", "LOK_POW_UZYT=40.5", "DOK_OZNACZENIE=1/2026"),
                row(8, "LOK_CENA_BRUTTO=600000", "TRAN_RODZAJ_RYNKU=", "TRAN_RODZAJ_TRANS=", "NIER_UDZIAL=", "DOK_OZNACZENIE=8/2026"));
        answer();

        assertThat(register.findSales(HERE, 500, SINCE)).containsExactly(
                new Sale(487168.97, 637276.9, 40.5, 400_000, LocalDate.of(2026, 7, 21)),
                new Sale(487168.97, 637276.9, 50, 600_000, LocalDate.of(2026, 7, 21)));
        server.verify();
    }

    @Test
    void findSales_takesTheDeedsPrice_onlyWhenNothingElseWasSoldInIt() {
        answer(row(1, "LOK_CENA_BRUTTO=0", "TRAN_CENA_BRUTTO=300000", "DOK_OZNACZENIE=1/2026"),
                row(2, "LOK_CENA_BRUTTO=0", "TRAN_CENA_BRUTTO=700000", "DOK_OZNACZENIE=2/2026"),
                row(3, "LOK_CENA_BRUTTO=0", "TRAN_CENA_BRUTTO=700000", "DOK_OZNACZENIE=2/2026", "LOK_FUNKCJA=garaz"));
        answer();

        assertThat(register.findSales(HERE, 500, SINCE)).extracting(Sale::price).containsExactly(300_000.0);
    }

    @Test
    void findSales_asksAboutTheArea_andNotTheExactBuilding() {
        server.expect(ExpectedCount.once(), request -> {
            String query = URLDecoder.decode(request.getURI().getRawQuery(), StandardCharsets.UTF_8);
            assertThat(query).contains("<gml:lowerCorner>486500 636500</gml:lowerCorner>",
                    "<gml:upperCorner>487500 637500</gml:upperCorner>", "<fes:Literal>2023-12-29</fes:Literal>")
                    .doesNotContain("486993").doesNotContain("Zmyślona");
        }).andRespond(withSuccess(page(), MediaType.APPLICATION_XML));

        assertThat(register.findSales(HERE, 500, SINCE)).isEmpty();
    }

    @Test
    void findSales_triesAgain_afterAnErrorPage() {
        server.expect(queryParam("startIndex", "0")).andRespond(withSuccess(BROKEN, MediaType.TEXT_HTML));
        server.expect(queryParam("startIndex", "0")).andRespond(withServerError());
        answer(row(1, "LOK_CENA_BRUTTO=400000", "DOK_OZNACZENIE=1/2026"));
        answer();

        assertThat(register.findSales(HERE, 500, SINCE)).hasSize(1);
    }

    @Test
    void findSales_fails_whenOnlyErrorPagesCome() {
        server.expect(ExpectedCount.manyTimes(), anything()).andRespond(withSuccess(BROKEN, MediaType.TEXT_HTML));

        assertThatThrownBy(() -> register.findSales(HERE, 500, SINCE)).isInstanceOf(RegisterAnswer.UnreadableException.class);
    }

    @Test
    void read_neverOpensWhatTheXmlNames() {
        String xml = "<!DOCTYPE a [<!ENTITY secret SYSTEM \"file:///etc/hostname\">]>" + page(row(1, "LOK_ADRES=&secret;"));

        assertThatThrownBy(() -> RegisterAnswer.read(xml.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(RegisterAnswer.UnreadableException.class);
    }

    private void answer(String... rows) {
        server.expect(anything()).andRespond(withSuccess(page(rows), MediaType.APPLICATION_XML));
    }

    private static String page(String... rows) {
        return """
                <wfs:FeatureCollection xmlns:ms="http://mapserver.gis.umn.edu/mapserver" xmlns:gml="http://www.opengis.net/gml/3.2"
                   xmlns:wfs="http://www.opengis.net/wfs/2.0">%s</wfs:FeatureCollection>""".formatted(String.join("", List.of(rows)));
    }

    //The layout of the real one. What isn't given is a flat of 50 m² sold on the open market.
    private static String row(int id, String... fields) {
        StringBuilder all = new StringBuilder();
        List<String> given = List.of(fields);
        for (String usual : List.of("TERYT=1465", "TRAN_RODZAJ_TRANS=wolnyRynek", "TRAN_RODZAJ_RYNKU=rynekWtorny",
                "NIER_UDZIAL=1/1", "LOK_FUNKCJA=mieszkalna", "LOK_POW_UZYT=50")) {
            String name = usual.substring(0, usual.indexOf('=') + 1);
            if (given.stream().noneMatch(field -> field.startsWith(name))) all.append(element(usual));
        }
        given.forEach(field -> all.append(element(field)));
        return """
                <wfs:member><ms:lokale gml:id="lokale.%1$d">
                  <gml:boundedBy><gml:Envelope><gml:lowerCorner>1 2</gml:lowerCorner></gml:Envelope></gml:boundedBy>
                  <ms:GEOMETRIA><gml:Point><gml:pos>487168.97 637276.9</gml:pos></gml:Point></ms:GEOMETRIA>
                  <ms:gid>%1$d</ms:gid>
                  <ms:DOK_DATA gml:id="d%1$d"><gml:timePosition>2026-07-21</gml:timePosition></ms:DOK_DATA>
                  %2$s</ms:lokale></wfs:member>""".formatted(id, all);
    }

    private static String element(String field) {
        String[] parts = field.split("=", 2);
        return "<ms:%1$s>%2$s</ms:%1$s>".formatted(parts[0], parts[1]);
    }
}
