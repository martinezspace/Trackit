package com.trackit.investmentservice.fx;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

//Average rates of the National Bank of Poland (table A). Free and without a key.
//https://api.nbp.pl/en.html
@Component
public class NbpClient {

    //NBP refuses longer periods
    public static final int MAX_DAYS = 93;

    private final RestClient restClient;

    @Autowired
    public NbpClient(@Value("${fx.nbp-url}") String baseUrl) {
        this(RestClient.builder().requestFactory(requestFactory()), baseUrl);
    }

    NbpClient(RestClient.Builder builder, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    private record Table(LocalDate effectiveDate, List<Rate> rates) {}

    private record Rate(String code, BigDecimal mid) {}

    //Both days included. Empty when nothing was published, such as on a weekend.
    public List<FxRate> getRates(LocalDate from, LocalDate to) {
        try {
            Table[] tables = restClient.get()
                    .uri("/exchangerates/tables/A/{from}/{to}/?format=json", from, to)
                    .retrieve()
                    .body(Table[].class);
            return Arrays.stream(tables)
                    .flatMap(table -> table.rates().stream()
                            .map(rate -> new FxRate(rate.code(), table.effectiveDate(), rate.mid())))
                    .toList();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) return List.of();
            throw e;
        }
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }
}
