package com.trackit.socialservice.client;

import com.trackit.socialservice.client.OwnerDataClient.Paid;
import com.trackit.socialservice.dto.client.TransactionsDTO;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OwnerDataClientTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);

    private final RestClient.Builder bank = RestClient.builder().baseUrl("http://bank");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(bank).build();
    private final OwnerDataClient client = new OwnerDataClient(RestClient.create(), bank.build());

    private final UUID owner = UUID.randomUUID();
    private final UUID account = UUID.randomUUID();

    @Test
    void sharedPayments_asksAsTheOwner_forOnlyTheseAccounts_withoutPersonalOnes() {
        server.expect(queryParam("accountIds", account.toString()))
                .andExpect(queryParam("withoutPersonal", "true"))
                .andExpect(queryParam("kind", "SPENDING"))
                .andExpect(header("X-User-Id", owner.toString()))
                .andRespond(withSuccess("""
                        {"content": [{"id": "%s", "amount": "12.50", "currency": "PLN", "bookingDate": "2026-12-02",
                          "payee": "Lidl", "description": "VISA 1234"}], "totalElements": 1}"""
                        .formatted(UUID.randomUUID()), MediaType.APPLICATION_JSON));

        TransactionsDTO found = client.sharedPayments(owner, List.of(account), FROM, TO, Paid.ALL, 20);

        assertThat(found.content().getFirst().payee()).isEqualTo("Lidl");
        server.verify();
    }

    @Test
    void sharedSummary_leavesOutPersonalOnes() {
        server.expect(queryParam("accountIds", account.toString()))
                .andExpect(queryParam("withoutPersonal", "true"))
                .andRespond(withSuccess("{\"accounts\": [], \"flows\": []}", MediaType.APPLICATION_JSON));

        client.sharedSummary(owner, List.of(account), FROM, TO, "PLN");

        server.verify();
    }

    @Test
    void sharedSpending_leavesOutPersonalOnes_andAsksForTheBudgetsPeriod() {
        server.expect(queryParam("accountIds", account.toString())).andExpect(queryParam("withoutPersonal", "true"))
                .andExpect(queryParam("period", "WEEK")).andExpect(queryParam("startDay", "3"))
                .andRespond(withSuccess("{\"from\": \"2026-12-30\", \"to\": \"2027-01-05\", \"categories\": []}", MediaType.APPLICATION_JSON));

        client.sharedSpending(owner, List.of(account), "WEEK", 3, FROM, "PLN");

        server.verify();
    }

    //No accounts means every account in the other services
    @Test
    void nothingShared_isNeverAskedFor() {
        assertThatThrownBy(() -> client.sharedPayments(owner, List.of(), FROM, TO, Paid.ALL, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.sharedSummary(owner, List.of(), FROM, TO, "PLN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.sharedSpending(owner, List.of(), "MONTH", 1, FROM, "PLN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.sharedBalances(owner, List.of(), FROM, TO, "PLN"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.sharedPortfolio(owner, List.of(), FROM, TO, "PLN"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
