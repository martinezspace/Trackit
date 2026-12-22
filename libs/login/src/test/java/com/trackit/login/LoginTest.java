package com.trackit.login;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

//With real signed tokens and a small server in Cognito's place, so that nothing about checking them is made up
class LoginTest {

    private static final String CLIENT = "web-app";
    private static final String KEY = "internal-key";
    private static final UUID USER = UUID.randomUUID();
    private static final UUID SOMEONE_ELSE = UUID.randomUUID();

    private static HttpServer pool;
    private static String issuer;
    private static RSAKey poolKey;

    @BeforeAll
    static void startPool() throws Exception {
        poolKey = new RSAKeyGenerator(2048).keyID("pool").generate();
        pool = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        issuer = "http://localhost:" + pool.getAddress().getPort() + "/pool";
        answer("/pool/.well-known/openid-configuration", """
                {"issuer":"%s","jwks_uri":"%s/keys","subject_types_supported":["public"]}""".formatted(issuer, issuer));
        answer("/pool/keys", new JWKSet(poolKey.toPublicJWK()).toString());
        pool.start();
    }

    @AfterAll
    static void stopPool() {
        pool.stop(0);
    }

    @Test
    void token_givesItsUser_whateverTheHeaderSays() {
        withLogin(app -> {
            assertThat(app.send(get("/api/mine").header("Authorization", "Bearer " + token(claims()))))
                    .isEqualTo("200 " + USER);
            assertThat(app.send(get("/api/mine").header("Authorization", "Bearer " + token(claims()))
                    .header("x-user-id", SOMEONE_ELSE))).isEqualTo("200 " + USER);
        });
    }

    @Test
    void request_isRefused_withoutAToken() {
        withLogin(app -> {
            assertThat(app.send(get("/api/mine"))).startsWith("401");
            assertThat(app.send(get("/api/mine").header("X-User-Id", SOMEONE_ELSE))).startsWith("401");
            assertThat(app.send(get("/api/mine").header("Authorization", "Basic abc"))).startsWith("401");
            assertThat(app.send(get("/v3/api-docs"))).startsWith("401");
        });
    }

    @Test
    void token_isRefused_whenItIsNotAnAccessTokenOfThisAppAndPool() throws Exception {
        Instant now = Instant.now();
        RSAKey otherKey = new RSAKeyGenerator(2048).keyID("pool").generate();
        withLogin(app -> {
            for (String wrong : new String[]{
                    token(claims().expirationTime(Date.from(now.minusSeconds(600)))),
                    token(claims().issuer("http://localhost/other-pool")),
                    token(claims().claim("client_id", "another-app")),
                    token(claims().claim("client_id", null)),
                    token(claims().claim("token_use", "id")),
                    //An app's own token, whose subject isn't a person
                    token(claims().subject(CLIENT)),
                    token(claims().subject(null)),
                    signed(claims(), otherKey),
                    new PlainJWT(claims().build()).serialize(),
                    "not-a-token", ""}) {
                assertThat(app.send(get("/api/mine").header("Authorization", "Bearer " + wrong))).startsWith("401");
            }
        });
    }

    @Test
    void otherService_saysWhoseDataItNeeds_onlyWithTheRightKey() {
        withLogin(app -> {
            assertThat(app.send(get("/api/mine").header("X-Internal-Key", KEY).header("X-User-Id", USER)))
                    .isEqualTo("200 " + USER);
            assertThat(app.send(get("/api/mine").header("X-Internal-Key", KEY))).isEqualTo("200 nobody");
            assertThat(app.send(get("/api/mine").header("X-Internal-Key", "guess").header("X-User-Id", USER)))
                    .startsWith("401");
        });
    }

    @Test
    void internalKey_opensNothing_whenTheServiceHasNone() {
        runner("login.issuer=" + issuer, "login.client-id=" + CLIENT).run(context ->
                assertThat(new App(context.getBean(FilterRegistrationBean.class))
                        .send(get("/api/mine").header("X-Internal-Key", "").header("X-User-Id", USER))).startsWith("401"));
    }

    @Test
    void publicPath_isOpen_butNeverKnowsAUser() {
        withLogin(app -> {
            assertThat(app.send(get("/api/pictures/7/logo").header("X-User-Id", USER))).isEqualTo("200 nobody");
            assertThat(app.send(get("/api/pictures/7/other").header("X-User-Id", USER))).startsWith("401");
        });
    }

    @Test
    void headerIsBelieved_onlyWhileThereIsNoIssuer() {
        runner("login.test-users=true", "login.open-docs=true").run(context -> {
            App app = new App(context.getBean(FilterRegistrationBean.class));
            assertThat(app.send(get("/api/mine").header("X-User-Id", USER))).isEqualTo("200 " + USER);
            assertThat(app.send(get("/api/mine"))).startsWith("401");
            assertThat(app.send(get("/v3/api-docs"))).isEqualTo("200 docs");
        });
        runner("login.test-users=true", "login.issuer=" + issuer, "login.client-id=" + CLIENT).run(context ->
                assertThat(new App(context.getBean(FilterRegistrationBean.class))
                        .send(get("/api/mine").header("X-User-Id", USER))).startsWith("401"));
    }

    @Test
    void service_doesNotStart_withoutALogin() {
        runner().run(context -> assertThat(context).hasFailed());
        runner("login.issuer=" + issuer).run(context -> assertThat(context).hasFailed());
    }

    @Test
    void answer_is503_whenThePoolCannotBeReached() {
        runner("login.issuer=http://localhost:1/pool", "login.client-id=" + CLIENT).run(context ->
                assertThat(new App(context.getBean(FilterRegistrationBean.class))
                        .send(get("/api/mine").header("Authorization", "Bearer " + token(claims())))).startsWith("503"));
    }

    @Test
    void everyWayOfReadingTheHeader_givesTheSameUser() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-USER-ID", SOMEONE_ELSE.toString());
        request.addHeader("Accept", "text/plain");

        RequestOfUser known = new RequestOfUser(request, USER.toString());
        assertThat(known.getHeader("x-user-id")).isEqualTo(USER.toString());
        assertThat(Collections.list(known.getHeaders("X-User-Id"))).containsExactly(USER.toString());
        assertThat(Collections.list(known.getHeaderNames())).containsExactlyInAnyOrder("Accept", "X-User-Id");

        RequestOfUser unknown = new RequestOfUser(request, null);
        assertThat(unknown.getHeader("X-User-Id")).isNull();
        assertThat(Collections.list(unknown.getHeaders("X-User-Id"))).isEmpty();
        assertThat(Collections.list(unknown.getHeaderNames())).containsExactly("Accept");
    }

    //Helpers

    private static void withLogin(Consumer<App> test) {
        runner("login.issuer=" + issuer, "login.client-id=" + CLIENT, "internal.key=" + KEY,
                "login.public-paths=/api/pictures/*/logo")
                .run(context -> test.accept(new App(context.getBean(FilterRegistrationBean.class))));
    }

    private static WebApplicationContextRunner runner(String... properties) {
        return new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(LoginAutoConfiguration.class)).withPropertyValues(properties);
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().subject(USER.toString()).issuer(issuer).claim("client_id", CLIENT)
                .claim("token_use", "access").issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plusSeconds(3600)));
    }

    private static String token(JWTClaimsSet.Builder claims) {
        return signed(claims, poolKey);
    }

    private static String signed(JWTClaimsSet.Builder claims, RSAKey key) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("pool").build(), claims.build());
            jwt.sign(new RSASSASigner(key));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void answer(String path, String json) {
        pool.createContext(path, exchange -> {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static class App {
        private final MockMvc mvc;

        App(FilterRegistrationBean<?> filter) {
            mvc = MockMvcBuilders.standaloneSetup(new Endpoints()).addFilters(filter.getFilter()).build();
        }

        String send(MockHttpServletRequestBuilder request) {
            try {
                var response = mvc.perform(request).andReturn().getResponse();
                return response.getStatus() + " " + response.getContentAsString();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @RestController
    static class Endpoints {
        @GetMapping({"/api/mine", "/api/pictures/{id}/logo", "/api/pictures/{id}/other"})
        String mine(@RequestHeader(value = "X-User-Id", required = false) UUID user) {
            return user == null ? "nobody" : user.toString();
        }

        @GetMapping("/v3/api-docs")
        String docs() {
            return "docs";
        }
    }
}
