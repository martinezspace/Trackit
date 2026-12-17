package com.trackit.priceworker;

import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EodhdProviderTest {

    private static final LocalDate FROM = LocalDate.of(2026, 1, 1);
    private static final String DAYS = """
            [{"date":"2026-01-05","open":9,"high":11,"low":9,"close":10.15,"adjusted_close":10.0,"volume":5},
             {"date":"2026-01-06","open":9,"high":11,"low":9,"close":10.25,"adjusted_close":10.2,"volume":5}]
            """;

    //Answers by the part of the address between the server and the question mark
    private final Map<String, String> answers = new LinkedHashMap<>();
    private final List<String> asked = new ArrayList<>();
    private final List<String> queries = new ArrayList<>();
    private int status = 200;

    private final EodhdProvider provider = new EodhdProvider("secret-key", address -> {
        String path = address.getPath().replace("/api", "");
        asked.add(path);
        queries.add(address.getQuery());
        String answer = answers.get(path);
        return response(status != 200 ? status : answer == null ? 404 : 200, answer == null ? "" : answer);
    });

    @Test
    void fetch_findsXtbTickersWithoutSearching() throws Exception {
        answers.put("/eod/SHR.XETRA", DAYS);
        answers.put("/splits/SHR.XETRA", "[]");

        PriceUpdate update = provider.fetch(request("SHR.DE", null, "EUR"));

        assertEquals("SHR.XETRA", update.symbol());
        assertEquals("EUR", update.currency());
        assertEquals(List.of(new PriceUpdate.Price(LocalDate.of(2026, 1, 5), new BigDecimal("10.15")),
                new PriceUpdate.Price(LocalDate.of(2026, 1, 6), new BigDecimal("10.25"))), update.prices());
        assertEquals(List.of("/eod/SHR.XETRA", "/splits/SHR.XETRA"), asked);
    }

    @Test
    void fetch_knowsTickersThatDifferAtXtb() throws Exception {
        answers.put("/eod/AMZ.XETRA", DAYS);

        assertEquals("AMZ.XETRA", provider.fetch(request("AMZN.DE", null, "EUR")).symbol());
    }

    @Test
    void fetch_searchesByIsin_preferringTheSameTickerAndCurrency() throws Exception {
        answers.put("/search/IE0000000001", """
                [{"Code":"OTH","Exchange":"LSE","Currency":"USD"},{"Code":"FND","Exchange":"F","Currency":"EUR"},
                 {"Code":"FND","Exchange":"XETRA","Currency":"EUR"},{"Code":"FNDX","Exchange":"AS","Currency":"EUR"}]
                """);
        answers.put("/eod/FND.XETRA", DAYS);

        assertEquals("FND.XETRA", provider.fetch(request("FND", "IE0000000001", "EUR")).symbol());
    }

    @Test
    void fetch_isUnknown_whenNothingTradesInTheRightCurrency() throws Exception {
        answers.put("/search/IE0000000001", """
                [{"Code":"FND","Exchange":"LSE","Currency":"USD"}]
                """);

        PriceUpdate update = provider.fetch(request("FND", "IE0000000001", "EUR"));

        assertNull(update.symbol());
        assertTrue(update.prices().isEmpty());
    }

    @Test
    void fetch_turnsPenceIntoPounds() throws Exception {
        answers.put("/search/GB0000000001", """
                [{"Code":"PNC","Exchange":"LSE","Currency":"GBX"}]
                """);
        answers.put("/eod/PNC.LSE", """
                [{"date":"2026-01-05","close":2512.5,"adjusted_close":2512.5}]
                """);

        PriceUpdate update = provider.fetch(request("PNC", "GB0000000001", "GBP"));

        assertEquals("GBX", update.symbolCurrency());
        assertEquals("GBP", update.currency());
        assertEquals(new BigDecimal("25.125"), update.prices().getFirst().close());
    }

    @Test
    void fetch_usesOneCall_whenTheSymbolIsKnownAndNothingSplit() throws Exception {
        answers.put("/eod/SHR.US", DAYS);

        provider.fetch(known("SHR.US"));

        assertEquals(List.of("/eod/SHR.US"), asked);
    }

    @Test
    void fetch_asksForSplits_whenPricesJumped() throws Exception {
        answers.put("/eod/SHR.US", """
                [{"date":"2026-01-05","close":100,"adjusted_close":10},{"date":"2026-01-06","close":10,"adjusted_close":10}]
                """);
        answers.put("/splits/SHR.US", """
                [{"date":"2026-01-06","split":"10.000000/1.000000"}]
                """);

        PriceUpdate.Split split = provider.fetch(known("SHR.US")).splits().getFirst();

        assertEquals(LocalDate.of(2026, 1, 6), split.splitDate());
        assertEquals(0, split.sharesBefore().compareTo(BigDecimal.ONE));
        assertEquals(0, split.sharesAfter().compareTo(BigDecimal.TEN));
    }

    @Test
    void fetch_leavesOutDaysWithoutAPrice() throws Exception {
        answers.put("/eod/SHR.US", """
                [{"date":"2026-01-05","close":null,"adjusted_close":null},{"date":"2026-01-06","close":0,"adjusted_close":0},
                 {"date":"2026-01-07","close":10,"adjusted_close":10}]
                """);

        assertEquals(1, provider.fetch(known("SHR.US")).prices().size());
    }

    @Test
    void fetch_stops_whenTheDailyLimitIsReached() {
        status = 402;

        assertThrows(MarketDataProvider.LimitReachedException.class, () -> provider.fetch(known("SHR.US")));
    }

    @Test
    void fetch_keepsTheKeyOutOfErrors() {
        status = 500;

        IOException error = assertThrows(IOException.class, () -> provider.fetch(known("SHR.US")));

        assertFalse(error.getMessage().contains("secret-key"));
    }

    @Test
    void fetchLogo_alsoTriesSmallLetters_withoutSendingTheKey() throws Exception {
        answers.put("/img/logos/US/shr.png", "image");

        assertEquals("image", new String(provider.fetchLogo("SHR.US"), StandardCharsets.UTF_8));
        assertEquals(List.of("/img/logos/US/SHR.png", "/img/logos/US/shr.png"), asked);
        assertTrue(queries.stream().allMatch(Objects::isNull));
    }

    @Test
    void fetchLogo_isNull_whenThereIsNone() throws Exception {
        assertNull(provider.fetchLogo("SHR.US"));
    }

    private static PriceRequest request(String ticker, String isin, String currency) {
        return new PriceRequest("id", ticker, isin, currency, null, null, FROM);
    }

    private static PriceRequest known(String symbol) {
        return new PriceRequest("id", "SHR.US", null, "USD", symbol, "USD", FROM);
    }

    private static HttpResponse<byte[]> response(int status, String text) {
        return new HttpResponse<>() {
            public int statusCode() { return status; }
            public byte[] body() { return text.getBytes(StandardCharsets.UTF_8); }
            public HttpRequest request() { return null; }
            public Optional<HttpResponse<byte[]>> previousResponse() { return Optional.empty(); }
            public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (name, value) -> true); }
            public Optional<SSLSession> sslSession() { return Optional.empty(); }
            public URI uri() { return null; }
            public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
        };
    }
}
