package com.trackit.investmentservice.property;

import com.trackit.investmentservice.config.OutsideRequests;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.StreamSupport;

//The government's address lookup (GUGiK), free and without a key. It's asked about an address, and never whose it is.
//Never log one, and addresses in errors are left out for the same reason.
@Component
public class AddressLookup {

    private final RestClient restClient;
    private final JsonMapper json = new JsonMapper();

    @Autowired
    public AddressLookup(@Value("${property.address-url}") String url) {
        this(RestClient.builder().requestFactory(OutsideRequests.factory()), url);
    }

    AddressLookup(RestClient.Builder builder, String url) {
        this.restClient = builder.baseUrl(url).build();
    }

    //Every address that fits, because villages share names. None when there's no such address.
    public List<Place> find(String town, String streetAndNumber) {
        String answer = restClient.get()
                .uri(uri -> uri.queryParam("request", "GetAddress").queryParam("address", "{address}")
                        .build(town.strip() + ", " + streetAndNumber.strip()))
                .retrieve().body(String.class);
        JsonNode found = read(answer);
        //A street without a number is a line on the map, not a place
        if (!found.path("type").asString("").equals("address")) return List.of();
        return StreamSupport.stream(found.path("results").spliterator(), false).map(AddressLookup::toPlace).distinct().toList();
    }

    //It answers with a sentence instead of JSON when it doesn't understand the address
    private JsonNode read(String answer) {
        try {
            return json.readTree(answer == null ? "" : answer);
        } catch (JacksonException e) {
            return json.createObjectNode();
        }
    }

    private static Place toPlace(JsonNode result) {
        String city = text(result, "city");
        String street = text(result, "street").replaceFirst("^ulica ", "");
        String code = text(result, "code");
        String address = (street.isEmpty() ? city : street) + " " + text(result, "number") + ", " + (code + " " + city).strip();
        //"{Polska,łódzkie,łaski,Buczek}": country, voivodeship, county and municipality
        String[] areas = text(result, "jednostka").replaceAll("[{}\"]", "").split(",");
        if (areas.length == 4 && !areas[3].equals(city)) address += " (%s, %s)".formatted(areas[3], areas[1]);
        return new Place(address, new BigDecimal(text(result, "y")), new BigDecimal(text(result, "x")));
    }

    private static String text(JsonNode node, String field) {
        return node.path(field).asString("").strip();
    }
}
