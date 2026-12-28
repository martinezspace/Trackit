package com.trackit.investmentservice.csv;

import java.util.Map;

//eMakler's files name a share only by mBank's own name, such as "NETFLIX INC". These are the shares whose ticker
//and ISIN are known. One that isn't here is still imported, but without market prices: it's valued at the price
//of its last trade until it's added. Shares on the Warsaw exchange have the exchange's names (WarsawNames).
final class EmaklerNames {

    //isin is null when it isn't certain
    record Share(String ticker, String isin) {}

    private static final Map<String, Share> SHARES = Map.of(
            "ASML HOLDING", new Share("ASML.US", "USN070592100"),
            "NETFLIX INC", new Share("NFLX.US", "US64110L1061"),
            "SERVICENOW", new Share("NOW.US", "US81762P1021"),
            "UBER", new Share("UBER.US", "US90353T1007"));

    private EmaklerNames() {}

    //Null when it isn't known. The exchange is "WWA-GPW" for Warsaw.
    static Share of(String name, String exchange) {
        Share share = SHARES.get(name);
        WarsawNames.Share inWarsaw = share == null && exchange.contains("GPW") ? WarsawNames.of(name) : null;
        return inWarsaw == null ? share : new Share(inWarsaw.ticker(), inWarsaw.isin());
    }
}
