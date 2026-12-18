package com.trackit.investmentservice.prices;

import java.util.Map;
import java.util.Optional;

//Where the browser finds a logo: Elbstream, https://elbstream.com/logos. It's free and needs no key, but
//- every page with a logo has to show a link to Elbstream
//- the images have to come straight from there, so don't store or forward them
//Something without a logo gets a 404.
public final class LogoAddress {

    private static final String ADDRESS = "https://api.elbstream.com/logos/%s/%s?format=png&size=128";

    //How EODHD ends a symbol, and how Elbstream does. American ones have no ending there.
    private static final Map<String, String> EXCHANGES = Map.ofEntries(
            Map.entry("US", ""),
            Map.entry("WAR", ".WA"),
            Map.entry("XETRA", ".DE"),
            Map.entry("PA", ".PA"),
            Map.entry("AS", ".AS"),
            Map.entry("MC", ".MC"),
            Map.entry("BR", ".BR"),
            Map.entry("LS", ".LS"),
            Map.entry("HE", ".HE"),
            Map.entry("SW", ".SW"),
            Map.entry("CO", ".CO"),
            Map.entry("ST", ".ST"),
            Map.entry("OL", ".OL"),
            Map.entry("LSE", ".L"));

    private LogoAddress() {}

    //symbol: what the price provider calls it. Both can be null.
    public static Optional<String> of(String isin, String symbol) {
        if (isin != null) return Optional.of(ADDRESS.formatted("isin", isin));
        int dot = symbol == null ? -1 : symbol.lastIndexOf('.');
        String exchange = dot < 0 ? null : EXCHANGES.get(symbol.substring(dot + 1));
        return exchange == null ? Optional.empty()
                : Optional.of(ADDRESS.formatted("symbol", symbol.substring(0, dot) + exchange));
    }
}
