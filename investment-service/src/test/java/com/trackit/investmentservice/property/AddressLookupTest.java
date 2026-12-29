package com.trackit.investmentservice.property;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AddressLookupTest {

    private MockRestServiceServer server;
    private AddressLookup lookup;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        lookup = new AddressLookup(builder, "https://address.test/uug/");
    }

    @Test
    void find_returnsThePlace() {
        server.expect(request -> assertThat(URLDecoder.decode(request.getURI().getRawQuery(), StandardCharsets.UTF_8))
                        .isEqualTo("request=GetAddress&address=Warszawa, Plac Defilad 1"))
                .andRespond(withSuccess("""
                        {"type": "address", "results": {"1": {"city": "Warszawa", "street": "Plac Defilad", "number": "1",
                         "code": "00-110", "jednostka": "{Polska,mazowieckie,Warszawa,Warszawa}", "x": "637005.05", "y": "486993.22"}}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(lookup.find(" Warszawa ", "Plac Defilad 1")).containsExactly(
                new Place("Plac Defilad 1, 00-110 Warszawa", new BigDecimal("486993.22"), new BigDecimal("637005.05")));
    }

    @Test
    void find_leavesOutTheWordForAStreet() {
        answer("""
                {"type": "address", "results": {"1": {"city": "Warszawa", "street": "ulica Puławska", "number": "100",
                 "code": "02-620", "jednostka": "{Polska,mazowieckie,Warszawa,Warszawa}", "x": "638279.89", "y": "483050.52"}}}
                """);

        assertThat(lookup.find("Warszawa", "Puławska 100")).extracting(Place::address).containsExactly("Puławska 100, 02-620 Warszawa");
    }

    @Test
    void find_tellsVillagesWithOneNameApart() {
        answer("""
                {"type": "address", "results": {
                 "1": {"city": "Dąbrówka", "street": null, "number": "5", "code": "98-113", "jednostka": "{Polska,łódzkie,łaski,Buczek}", "x": "508614.89", "y": "409111.89"},
                 "2": {"city": "Dąbrówka", "street": null, "number": "5", "code": "38-211", "jednostka": "{Polska,podkarpackie,jasielski,Brzyska}", "x": "673402.35", "y": "214634.75"}}}
                """);

        assertThat(lookup.find("Dąbrówka", "5")).extracting(Place::address)
                .containsExactly("Dąbrówka 5, 98-113 Dąbrówka (Buczek, łódzkie)", "Dąbrówka 5, 38-211 Dąbrówka (Brzyska, podkarpackie)");
    }

    @Test
    void find_isEmpty_withoutSuchAnAddress_orWhenItIsntUnderstood() {
        answer("{\"type\": \"address\", \"found objects\": null, \"results\": null}");
        assertThat(lookup.find("Nibylandia", "Zmyślona 1")).isEmpty();

        server.reset();
        answer("{\"type\": \"street\", \"results\": {\"1\": {\"street\": \"ulica Puławska\", \"x\": \"1\", \"y\": \"2\"}}}");
        assertThat(lookup.find("Warszawa", "Puławska")).isEmpty();

        server.reset();
        answer("Blad zapytania.");
        assertThat(lookup.find("Warszawa", "100/5, Puławska")).isEmpty();
    }

    private void answer(String json) {
        server.expect(anything()).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }
}
