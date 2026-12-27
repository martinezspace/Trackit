package com.trackit.socialservice.client;

import com.trackit.socialservice.exception.UnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MyDataClientTest {

    private final RestClient.Builder investments = RestClient.builder().baseUrl("http://investments");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(investments).build();
    private final MyDataClient client = new MyDataClient(investments.build(), RestClient.create());
    private final UUID me = UUID.randomUUID();

    @Test
    void investments_asksAsTheUser() {
        server.expect(requestTo("http://investments/api/my-data")).andExpect(method(HttpMethod.GET))
                .andExpect(header("X-User-Id", me.toString()))
                .andRespond(withSuccess("{\"accounts\": [{\"name\": \"XTB\", \"closedAt\": null}]}", MediaType.APPLICATION_JSON));

        assertThat(client.investments(me).get("accounts").getFirst()).containsEntry("name", "XTB").containsEntry("closedAt", null);
    }

    @Test
    void deleteInvestments_asksAsTheUser() {
        server.expect(requestTo("http://investments/api/my-data")).andExpect(method(HttpMethod.DELETE))
                .andExpect(header("X-User-Id", me.toString())).andRespond(withNoContent());

        client.deleteInvestments(me);

        server.verify();
    }

    @Test
    void deleteInvestments_passesOnWhyItWasRefused() {
        server.expect(method(HttpMethod.DELETE)).andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\": \"An import is still running. Wait for it or stop it first.\"}"));

        assertThatThrownBy(() -> client.deleteInvestments(me)).isInstanceOf(IllegalStateException.class)
                .hasMessage("An import is still running. Wait for it or stop it first.");
    }

    @Test
    void failures_areExplained_withoutWhatTheServiceSaid() {
        server.expect(method(HttpMethod.DELETE)).andRespond(withServerError().body("details"));
        server.expect(method(HttpMethod.GET)).andRespond(withServerError().body("details"));

        assertThatThrownBy(() -> client.deleteInvestments(me)).isInstanceOf(UnavailableException.class).hasMessage(MyDataClient.NOT_DELETED);
        assertThatThrownBy(() -> client.investments(me)).isInstanceOf(UnavailableException.class).hasMessage(MyDataClient.NOT_COLLECTED);
    }
}
