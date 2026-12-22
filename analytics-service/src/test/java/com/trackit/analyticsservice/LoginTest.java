package com.trackit.analyticsservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

//With the login on, as when deployed. How tokens are checked is tested in libs/login.
@SpringBootTest(properties = {"login.test-users=false", "login.open-docs=false",
        "login.issuer=http://localhost:1/pool", "login.client-id=web-app"})
@AutoConfigureMockMvc
class LoginTest {

    private static final List<String> OPEN = List.of();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping addresses;

    @MockitoBean
    private JwtDecoder decoder;

    @Test
    void everyAddress_isRefused_whenOnlyTheHeaderSaysWhoItIs() throws Exception {
        List<String> letIn = new ArrayList<>();
        int asked = 0;
        for (var mapping : addresses.getHandlerMethods().keySet()) {
            for (String path : mapping.getPatternValues()) {
                if (path.equals("/error") || OPEN.contains(path)) continue;
                var methods = mapping.getMethodsCondition().getMethods();
                for (RequestMethod method : methods.isEmpty() ? List.of(RequestMethod.GET) : methods) {
                    int status = mockMvc.perform(request(HttpMethod.valueOf(method.name()),
                                    path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString()))
                                    .header("X-User-Id", UUID.randomUUID()))
                            .andReturn().getResponse().getStatus();
                    asked++;
                    if (status != 401) letIn.add(method + " " + path + " " + status);
                }
            }
        }
        assertThat(letIn).isEmpty();
        assertThat(asked).isGreaterThan(5);
    }

    @Test
    void token_letsItsUserIn() throws Exception {
        when(decoder.decode("good")).thenReturn(Jwt.withTokenValue("good").header("alg", "RS256")
                .subject(UUID.randomUUID().toString()).build());

        assertThat(mockMvc.perform(request(HttpMethod.GET, "/api/analytics/net-worth?from=2026-01-01&to=2026-01-31").header("Authorization", "Bearer good"))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
    }
}
