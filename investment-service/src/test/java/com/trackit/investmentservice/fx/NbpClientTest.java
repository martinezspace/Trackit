package com.trackit.investmentservice.fx;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NbpClientTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 10);
    private static final LocalDate TO = LocalDate.of(2026, 12, 11);
    private static final String URL = "https://nbp.test/api/exchangerates/tables/A/2026-12-10/2026-12-11/?format=json";

    private MockRestServiceServer server;
    private NbpClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new NbpClient(builder, "https://nbp.test/api");
    }

    @Test
    void getRates_returnsEveryRateOfEveryDay() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                [{"table":"A","no":"240/A/NBP/2026","effectiveDate":"2026-12-10",
                  "rates":[{"currency":"dolar amerykański","code":"USD","mid":4.1301}]},
                 {"table":"A","no":"241/A/NBP/2026","effectiveDate":"2026-12-11",
                  "rates":[{"currency":"dolar amerykański","code":"USD","mid":4.1325},
                           {"currency":"forint (Węgry)","code":"HUF","mid":0.012161}]}]
                """, MediaType.APPLICATION_JSON));

        assertThat(client.getRates(FROM, TO)).containsExactly(
                new FxRate("USD", FROM, new BigDecimal("4.1301")),
                new FxRate("USD", TO, new BigDecimal("4.1325")),
                new FxRate("HUF", TO, new BigDecimal("0.012161")));
    }

    @Test
    void getRates_returnsEmpty_whenNothingWasPublished() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND).body("404 NotFound - Brak danych"));

        assertThat(client.getRates(FROM, TO)).isEmpty();
    }

    @Test
    void getRates_throws_whenNbpHasAProblem() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.getRates(FROM, TO)).isInstanceOf(HttpServerErrorException.class);
    }
}
