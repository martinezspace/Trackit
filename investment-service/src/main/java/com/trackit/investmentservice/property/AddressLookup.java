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
import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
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

    //By name. None in a village without street names.
    public List<Street> findStreets(String townId) {
        return ask(Map.of("request", "GetStreet", "simc", townId))
                .map(each -> new Street(text(each, "ulic"), streetName(each)))
                .distinct()
                .sorted(Comparator.comparing(Street::name, Collator.getInstance(Locale.of("pl"))::compare))
                .toList();
    }

    //Every number on a street, or in a town without streets, from the lowest. The register can miss new buildings.
    public List<HouseNumber> findNumbers(String townId, String streetId) {
        Map<String, String> query = streetId == null
                ? Map.of("request", "GetAddresses", "simc", townId)
                : Map.of("request", "GetAddresses", "simc", townId, "ulic", streetId);
        return ask(query)
                .filter(each -> !text(each, "number").isEmpty())
                .map(each -> new HouseNumber(text(each, "number"), toPlace(each)))
                .distinct()
                .sorted(Comparator.comparingInt((HouseNumber each) -> leadingNumber(each.number())).thenComparing(HouseNumber::number))
                .toList();
    }

    private Stream<JsonNode> ask(Map<String, String> query) {
        String answer = restClient.get()
                .uri(uri -> {
                    query.forEach(uri::queryParam);
                    return uri.build();
                })
                .retrieve().body(String.class);
        return StreamSupport.stream(read(answer).path("results").spliterator(), false);
    }

    //9 in "9A", so that it's before 10
    private static int leadingNumber(String number) {
        String digits = number.replaceFirst("\\D.*", "");
        return digits.isEmpty() || digits.length() > 9 ? Integer.MAX_VALUE : Integer.parseInt(digits);
    }

    private static String streetName(JsonNode result) {
        return text(result, "street").replaceFirst("^ulica ", "");
    }

    //It answers with a sentence instead of JSON when it doesn't understand the question
    private JsonNode read(String answer) {
        try {
            return json.readTree(answer == null ? "" : answer);
        } catch (JacksonException e) {
            return json.createObjectNode();
        }
    }

    private static Place toPlace(JsonNode result) {
        String city = text(result, "city");
        String street = streetName(result);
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
