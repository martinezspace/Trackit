package com.trackit.priceworker;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.StreamSupport;

/**
 * EODHD, https://eodhd.com/financial-apis. Every request counts as one call, however many days it covers.
 * The free plan has 20 calls a day and prices of the last year, but every split.
 * The key is part of the address, so never log an address.
 */
public class EodhdProvider implements MarketDataProvider {

    private static final String BASE_URL = "https://eodhd.com/api";
    private static final String LOGO_URL = "https://eodhd.com/img/logos/";

    /** The end of XTB's tickers: where the share trades and in what. London is missing, because it has several currencies. */
    private static final Map<String, Market> MARKETS = Map.ofEntries(
            Map.entry("US", new Market("US", "USD")),
            Map.entry("PL", new Market("WAR", "PLN")),
            Map.entry("DE", new Market("XETRA", "EUR")),
            Map.entry("FR", new Market("PA", "EUR")),
            Map.entry("NL", new Market("AS", "EUR")),
            Map.entry("ES", new Market("MC", "EUR")),
            Map.entry("BE", new Market("BR", "EUR")),
            Map.entry("PT", new Market("LS", "EUR")),
            Map.entry("FI", new Market("HE", "EUR")),
            Map.entry("CH", new Market("SW", "CHF")),
            Map.entry("DK", new Market("CO", "DKK")),
            Map.entry("SE", new Market("ST", "SEK")),
            Map.entry("NO", new Market("OL", "NOK")));

    /** Where XTB doesn't use the exchange's own ticker. */
    private static final Map<String, String> DIFFERENT_AT_XTB = Map.of(
            "AMZN.DE", "AMZ.XETRA",
            "SAN1.ES", "SAN.MC");

    /** When an ISIN trades in several places in the same currency, the first of these is used. */
    private static final List<String> PREFERRED = List.of("US", "WAR", "LSE", "XETRA", "AS", "PA", "MC", "SW");

    /** A dividend moves the adjusted price by a few percent, the smallest usual split by 9. */
    private static final double SPLIT_JUMP = 0.07;

    private record Market(String exchange, String currency) {}

    private record Symbol(String code, String currency) {}

    /** Sends a request for an address and gives back the answer. Replaced in tests. */
    interface Http {
        HttpResponse<byte[]> get(URI address) throws IOException, InterruptedException;
    }

    private final String apiKey;
    private final Http http;
    private final ObjectMapper json = new ObjectMapper();

    public EodhdProvider(String apiKey) {
        this(apiKey, overTheInternet());
    }

    EodhdProvider(String apiKey, Http http) {
        this.apiKey = apiKey;
        this.http = http;
    }

    @Override
    public String name() {
        return "EODHD";
    }

    @Override
    public PriceUpdate fetch(PriceRequest request) throws IOException, InterruptedException, LimitReachedException {
        boolean firstTime = request.symbol() == null;
        Symbol symbol = firstTime ? findSymbol(request) : new Symbol(request.symbol(), request.symbolCurrency());
        JsonNode days = symbol == null ? null : get("/eod/" + symbol.code(), "&from=" + request.from());
        if (days == null) return new PriceUpdate(request.instrumentId(), name(), null, null, null, List.of(), List.of());

        List<PriceUpdate.Split> splits = firstTime || mayHaveSplit(days) ? splits(symbol, request.from()) : List.of();
        boolean pence = "GBX".equals(symbol.currency());
        return new PriceUpdate(request.instrumentId(), name(), symbol.code(), symbol.currency(),
                pence ? "GBP" : symbol.currency(), prices(days, pence), splits);
    }

    /** Needs no key and isn't counted as a call. Some names are only there in small letters. */
    @Override
    public byte[] fetchLogo(String symbol) throws IOException, InterruptedException {
        int dot = symbol.lastIndexOf('.');
        String exchange = symbol.substring(dot + 1);
        String code = symbol.substring(0, dot);
        for (String name : List.of(code, code.toLowerCase(Locale.ROOT))) {
            HttpResponse<byte[]> response =
                    http.get(URI.create(LOGO_URL + exchange + "/" + URLEncoder.encode(name, StandardCharsets.UTF_8) + ".png"));
            if (response.statusCode() == 200) return response.body();
            if (response.statusCode() != 404) throw new IOException("EODHD answered " + response.statusCode());
        }
        return null;
    }

    /** Null when it can't be found. */
    private Symbol findSymbol(PriceRequest request) throws IOException, InterruptedException, LimitReachedException {
        String ticker = request.ticker();
        int dot = ticker == null ? -1 : ticker.lastIndexOf('.');
        Market market = dot < 0 ? null : MARKETS.get(ticker.substring(dot + 1));
        if (market != null) {
            String code = DIFFERENT_AT_XTB.getOrDefault(ticker, ticker.substring(0, dot) + "." + market.exchange());
            return new Symbol(code, market.currency());
        }
        boolean london = ticker != null && ticker.endsWith(".UK");
        if (request.isin() != null) return search(request.isin(), ticker, request.currency(), null);
        return london ? search(ticker.substring(0, dot), ticker.substring(0, dot), request.currency(), "LSE") : null;
    }

    private Symbol search(String text, String ticker, String currency, String onlyExchange)
            throws IOException, InterruptedException, LimitReachedException {
        JsonNode found = get("/search/" + URLEncoder.encode(text, StandardCharsets.UTF_8),
                onlyExchange == null ? "" : "&exchange=" + onlyExchange);
        if (found == null) return null;
        return StreamSupport.stream(found.spliterator(), false)
                .filter(each -> onlyExchange == null || onlyExchange.equals(each.path("Exchange").asText()))
                //A search by name also finds similar ones
                .filter(each -> onlyExchange == null || each.path("Code").asText().equals(ticker))
                .filter(each -> currency == null || currency.equals(inMainUnit(each.path("Currency").asText())))
                .min(Comparator.<JsonNode>comparingInt(each -> each.path("Code").asText().equals(ticker) ? 0 : 1)
                        .thenComparingInt(each -> {
                            int place = PREFERRED.indexOf(each.path("Exchange").asText());
                            return place < 0 ? PREFERRED.size() : place;
                        }))
                .map(each -> new Symbol(each.path("Code").asText() + "." + each.path("Exchange").asText(),
                        each.path("Currency").asText()))
                .orElse(null);
    }

    private static String inMainUnit(String currency) {
        return "GBX".equals(currency) ? "GBP" : currency;
    }

    private static List<PriceUpdate.Price> prices(JsonNode days, boolean pence) {
        List<PriceUpdate.Price> prices = new ArrayList<>();
        for (JsonNode day : days) {
            BigDecimal close = day.path("close").decimalValue();
            if (close.signum() <= 0) continue;
            prices.add(new PriceUpdate.Price(LocalDate.parse(day.path("date").asText()),
                    pence ? close.movePointLeft(2) : close));
        }
        return prices;
    }

    /** The adjusted price is the real one, changed by later splits and dividends. A split changes how far apart they are. */
    private static boolean mayHaveSplit(JsonNode days) {
        double before = 0;
        for (JsonNode day : days) {
            double close = day.path("close").asDouble();
            double ratio = close == 0 ? 0 : day.path("adjusted_close").asDouble() / close;
            if (ratio == 0) continue;
            if (before != 0 && Math.abs(before / ratio - 1) > SPLIT_JUMP) return true;
            before = ratio;
        }
        return false;
    }

    /** EODHD writes a 10-for-1 split as "10.000000/1.000000". */
    private List<PriceUpdate.Split> splits(Symbol symbol, LocalDate from)
            throws IOException, InterruptedException, LimitReachedException {
        JsonNode found = get("/splits/" + symbol.code(), "&from=" + from);
        List<PriceUpdate.Split> splits = new ArrayList<>();
        if (found == null) return splits;
        for (JsonNode split : found) {
            String[] shares = split.path("split").asText().split("/");
            BigDecimal after = new BigDecimal(shares[0].trim());
            BigDecimal before = new BigDecimal(shares[1].trim());
            if (after.signum() <= 0 || before.signum() <= 0 || after.compareTo(before) == 0) continue;
            splits.add(new PriceUpdate.Split(LocalDate.parse(split.path("date").asText()), before, after));
        }
        return splits;
    }

    /** Null when EODHD doesn't know it. Errors never contain the address, because the key is in it. */
    private JsonNode get(String path, String query) throws IOException, InterruptedException, LimitReachedException {
        URI address = URI.create(BASE_URL + path + "?api_token=" + apiKey + "&fmt=json" + query);
        HttpResponse<byte[]> response = http.get(address);
        return switch (response.statusCode()) {
            case 200 -> json.readerFor(JsonNode.class)
                    .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                    .readValue(response.body());
            case 404 -> null;
            case 402, 429 -> throw new LimitReachedException();
            default -> throw new IOException("EODHD answered " + response.statusCode());
        };
    }

    private static Http overTheInternet() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        return address -> client.send(HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(30)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }
}
