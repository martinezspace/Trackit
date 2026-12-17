package com.trackit.priceworker;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceUpdaterTest {

    private static final String DUE = """
            [{"instrumentId":"1","ticker":"ONE.US","from":"2026-01-01"},{"instrumentId":"2","ticker":"TWO.US","from":"2026-01-01"},
             {"instrumentId":"3","ticker":"THREE.US","from":"2026-01-01","addedLater":true}]
            """;

    private static final String DUE_LOGOS = """
            [{"instrumentId":"1","symbol":"ONE.US"},{"instrumentId":"2","symbol":"TWO.US"}]
            """;

    private final List<String> saved = new ArrayList<>();
    private final List<String> logos = new ArrayList<>();
    private final List<String> log = new ArrayList<>();
    private HttpServer investmentService;

    @BeforeEach
    void setUp() throws IOException {
        investmentService = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        investmentService.createContext("/api/price-updates", exchange -> {
            boolean allowed = "key".equals(exchange.getRequestHeaders().getFirst("X-Internal-Key"));
            boolean post = exchange.getRequestMethod().equals("POST");
            if (allowed && post) saved.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = allowed && !post ? DUE.getBytes(StandardCharsets.UTF_8) : new byte[0];
            exchange.sendResponseHeaders(!allowed ? 403 : post ? 204 : 200, body.length == 0 ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        investmentService.createContext("/api/price-updates/logos", exchange -> {
            boolean put = exchange.getRequestMethod().equals("PUT");
            if (put) logos.add(exchange.getRequestURI().getPath() + " " + exchange.getRequestBody().readAllBytes().length);
            byte[] body = put ? new byte[0] : DUE_LOGOS.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(put ? 204 : 200, put ? -1 : body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        investmentService.start();
    }

    @AfterEach
    void tearDown() {
        investmentService.stop(0);
    }

    @Test
    void run_savesWhatTheProviderAnswered() throws Exception {
        assertEquals("3 of 3 updated, 0 unknown, 0 failed, 1 logos found", updater("key", PriceUpdaterTest::answer).run());

        assertEquals(3, saved.size());
        assertEquals(List.of(), log.stream().filter(line -> line.startsWith("Logos")).toList());
        assertTrue(saved.getFirst().contains("\"prices\":[{\"date\":\"2026-01-05\",\"close\":12.5}]"), saved.getFirst());
    }

    @Test
    void run_savesLogos_alsoThatThereIsNone() throws Exception {
        updater("key", PriceUpdaterTest::answer).run();

        assertEquals(List.of("/api/price-updates/logos/1 2", "/api/price-updates/logos/2 0"), logos);
    }

    @Test
    void run_goesOn_whenOneFails() throws Exception {
        String result = updater("key", request -> {
            if (request.instrumentId().equals("1")) throw new IOException("EODHD answered 500");
            return answer(request);
        }).run();

        assertEquals("2 of 3 updated, 0 unknown, 1 failed, 1 logos found", result);
    }

    @Test
    void run_stops_whenTheLimitIsReached() throws Exception {
        String result = updater("key", request -> {
            if (request.instrumentId().equals("2")) throw new MarketDataProvider.LimitReachedException();
            return answer(request);
        }).run();

        assertEquals("1 of 3 updated, 0 unknown, 0 failed, 1 logos found", result);
        assertEquals(1, saved.size());
    }

    @Test
    void run_throwsException_whenTheKeyIsWrong() {
        assertThrows(IOException.class, () -> updater("wrong", PriceUpdaterTest::answer).run());
    }

    private interface Answer {
        PriceUpdate to(PriceRequest request) throws IOException, MarketDataProvider.LimitReachedException;
    }

    private PriceUpdater updater(String key, Answer answer) {
        MarketDataProvider provider = new MarketDataProvider() {
            public String name() { return "TEST"; }
            public byte[] fetchLogo(String symbol) { return symbol.equals("ONE.US") ? new byte[]{1, 2} : null; }
            public PriceUpdate fetch(PriceRequest request) throws IOException, LimitReachedException { return answer.to(request); }
        };
        String address = "http://localhost:" + investmentService.getAddress().getPort();
        return new PriceUpdater(provider, new InvestmentServiceClient(address, key), log::add);
    }

    private static PriceUpdate answer(PriceRequest request) {
        return new PriceUpdate(request.instrumentId(), "TEST", request.ticker(), "USD", "USD",
                List.of(new PriceUpdate.Price(LocalDate.of(2026, 1, 5), new BigDecimal("12.5"))), List.of());
    }
}
