package com.trackit.investmentservice.property;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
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
    void findStreets_isByName_withoutTheWordForAStreet() {
        expect("request=GetStreet&simc=0918123", """
                {"type": "street", "found objects": 3, "results": {
                 "1": {"street": "ulica Świętokrzyska", "ulic": "21971", "geometry_wkt": "LINESTRING(1 2,3 4)"},
                 "2": {"street": "ulica Puławska", "ulic": "18102"}, "3": {"street": "Aleja 3 Maja", "ulic": "45521"}}}
                """);

        assertThat(lookup.findStreets("0918123"))
                .containsExactly(new Street("45521", "Aleja 3 Maja"), new Street("18102", "Puławska"), new Street("21971", "Świętokrzyska"));
    }

    @Test
    void findNumbers_isFromTheLowest_withThePlaceOfEach() {
        expect("request=GetAddresses&simc=0918123&ulic=18102", """
                {"type": "address", "results": {
                 "1": {"city": "Warszawa", "street": "ulica Puławska", "number": "100", "code": "02-620", "jednostka": "{Polska,mazowieckie,Warszawa,Warszawa}", "x": "638279.89", "y": "483050.52"},
                 "2": {"city": "Warszawa", "street": "ulica Puławska", "number": "9B", "code": "02-515", "jednostka": "{Polska,mazowieckie,Warszawa,Warszawa}", "x": "1", "y": "2"},
                 "3": {"city": "Warszawa", "street": "ulica Puławska", "number": "9", "code": "02-515", "jednostka": "{Polska,mazowieckie,Warszawa,Warszawa}", "x": "1", "y": "2"}}}
                """);

        assertThat(lookup.findNumbers("0918123", "18102")).extracting(HouseNumber::number).containsExactly("9", "9B", "100");
        assertThat(lookup.findNumbers("0918123", "18102").getLast().place())
                .isEqualTo(new Place("Puławska 100, 02-620 Warszawa", new BigDecimal("483050.52"), new BigDecimal("638279.89")));
    }

    @Test
    void findNumbers_worksWithoutStreets_andSaysWhichVillageItIs() {
        expect("request=GetAddresses&simc=0700476", """
                {"type": "address", "results": {"1": {"city": "Dąbrówka", "street": null, "number": "5", "code": "98-113",
                 "jednostka": "{Polska,łódzkie,łaski,Buczek}", "x": "508614.89", "y": "409111.89"}}}
                """);

        assertThat(lookup.findNumbers("0700476", null)).extracting(each -> each.place().address())
                .containsExactly("Dąbrówka 5, 98-113 Dąbrówka (Buczek, łódzkie)");
    }

    @Test
    void find_isEmpty_whenThereIsNothing_orTheQuestionIsntUnderstood() {
        expect("request=GetStreet&simc=0000001", "{\"type\": \"street\", \"found objects\": 0, \"results\": null}");
        assertThat(lookup.findStreets("0000001")).isEmpty();

        server.reset();
        expect("request=GetStreet&simc=0000001", "Blad zapytania.");
        assertThat(lookup.findStreets("0000001")).isEmpty();
    }

    //In any order, because the query comes from a map
    private void expect(String query, String json) {
        server.expect(ExpectedCount.manyTimes(), request ->
                        assertThat(request.getURI().getRawQuery().split("&")).containsExactlyInAnyOrder(query.split("&")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }
}
