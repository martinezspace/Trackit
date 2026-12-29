package com.trackit.investmentservice.property;

import com.trackit.investmentservice.config.OutsideRequests;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Flats that were sold, from the national register of property prices (Rejestr Cen Nieruchomości), kept by counties
 * from notarial deeds. Free and without a key since February 2026. Counties are late with it, some by years.
 * https://www.geoportal.gov.pl/pl/dane/rejestr-cen-nieruchomosci-rcn/
 */
@Component
public class PriceRegister {

    private static final int PAGE = 1000;
    private static final int MOST_PAGES = 10;
    private static final int TRIES = 4;
    //Dearer or cheaper metres are mistakes in the register, or not a real sale
    private static final double LOWEST = 1_500;
    private static final double HIGHEST = 60_000;

    private static final String FILTER = """
            <fes:Filter xmlns:fes="http://www.opengis.net/fes/2.0" xmlns:gml="http://www.opengis.net/gml/3.2"><fes:And>\
            <fes:PropertyIsGreaterThanOrEqualTo><fes:ValueReference>DOK_DATA</fes:ValueReference>\
            <fes:Literal>%s</fes:Literal></fes:PropertyIsGreaterThanOrEqualTo>\
            <fes:BBOX><fes:ValueReference>GEOMETRIA</fes:ValueReference><gml:Envelope srsName="urn:ogc:def:crs:EPSG::2180">\
            <gml:lowerCorner>%d %d</gml:lowerCorner><gml:upperCorner>%d %d</gml:upperCorner></gml:Envelope></fes:BBOX>\
            </fes:And></fes:Filter>""";

    private final RestClient restClient;

    @Autowired
    public PriceRegister(@Value("${property.register-url}") String url) {
        this(RestClient.builder().requestFactory(OutsideRequests.factory()), url);
    }

    PriceRegister(RestClient.Builder builder, String url) {
        this.restClient = builder.baseUrl(url).build();
    }

    //Within a square around the place. It's rounded to 100 m, so that the register isn't told exactly which building.
    public List<Sale> findSales(Place place, int metres, LocalDate since) {
        long north = Math.round(place.north().doubleValue() / 100) * 100;
        long east = Math.round(place.east().doubleValue() / 100) * 100;
        String filter = FILTER.formatted(since, north - metres, east - metres, north + metres, east + metres);

        //A page can be shorter than asked for, so only an empty one is the end. Pages can repeat a row.
        Map<String, Map<String, String>> rows = new TreeMap<>();
        int start = 0;
        for (int page = 0; page < MOST_PAGES; page++) {
            List<Map<String, String>> found = load(filter, start);
            if (found.isEmpty()) break;
            found.forEach(row -> rows.put(row.getOrDefault("gid", ""), row));
            start += found.size();
        }
        Map<String, Long> soldTogether = rows.values().stream().collect(Collectors.groupingBy(PriceRegister::deed, Collectors.counting()));
        List<Sale> sales = new ArrayList<>();
        for (Map<String, String> row : rows.values()) toSale(row, soldTogether.get(deed(row)) == 1).ifPresent(sales::add);
        //The same sale can be there twice
        return sales.stream().distinct().toList();
    }

    //Now and then it answers 200 with an error page, and the next try works
    private List<Map<String, String>> load(String filter, int start) {
        RuntimeException failure = null;
        for (int i = 0; i < TRIES; i++) {
            try {
                byte[] answer = restClient.get()
                        .uri(uri -> uri.queryParam("service", "WFS").queryParam("version", "2.0.0")
                                .queryParam("request", "GetFeature").queryParam("typeNames", "ms:lokale")
                                .queryParam("count", PAGE).queryParam("startIndex", start)
                                .queryParam("filter", "{filter}").build(filter))
                        //It can't compress with deflate properly, which would be asked for too
                        .header(HttpHeaders.ACCEPT_ENCODING, "gzip")
                        .retrieve().body(byte[].class);
                return RegisterAnswer.read(answer);
            } catch (ResourceAccessException e) {
                //It didn't answer at all, and the user may be waiting for all the tries
                throw e;
            } catch (RestClientException | RegisterAnswer.UnreadableException e) {
                failure = e;
            }
        }
        throw failure;
    }

    private static String deed(Map<String, String> row) {
        return row.getOrDefault("DOK_OZNACZENIE", "") + "|" + row.getOrDefault("DOK_DATA", "") + "|" + row.getOrDefault("TERYT", "");
    }

    //Only whole flats sold on the open market. Without its own price, the deed's counts when nothing else was sold in it.
    private static Optional<Sale> toSale(Map<String, String> row, boolean alone) {
        if (!"mieszkalna".equals(row.get("LOK_FUNKCJA"))) return Optional.empty();
        if (!"wolnyRynek".equals(row.getOrDefault("TRAN_RODZAJ_TRANS", "wolnyRynek"))) return Optional.empty();
        if (!"1/1".equals(row.getOrDefault("NIER_UDZIAL", "1/1"))) return Optional.empty();
        //New flats from a developer have other prices than the same ones sold later
        if ("rynekPierwotny".equals(row.get("TRAN_RODZAJ_RYNKU"))) return Optional.empty();
        try {
            String[] point = row.getOrDefault("GEOMETRIA", "").split("\\s+");
            double price = Double.parseDouble(row.getOrDefault("LOK_CENA_BRUTTO", "0"));
            if (price <= 0 && alone) price = Double.parseDouble(row.getOrDefault("TRAN_CENA_BRUTTO", "0"));
            Sale sale = new Sale(Double.parseDouble(point[0]), Double.parseDouble(point[1]),
                    Double.parseDouble(row.getOrDefault("LOK_POW_UZYT", "0").replace(',', '.')), price,
                    LocalDate.parse(row.getOrDefault("DOK_DATA", "").substring(0, 10)));
            boolean makesSense = sale.area() >= 12 && sale.pricePerMetre() >= LOWEST && sale.pricePerMetre() <= HIGHEST;
            return makesSense ? Optional.of(sale) : Optional.empty();
        } catch (RuntimeException e) {
            //Counties fill it in by hand, so some rows can't be read
            return Optional.empty();
        }
    }
}
