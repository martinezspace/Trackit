package com.trackit.priceworker;

import java.io.IOException;

/** Where prices come from. To switch, write another one and choose it in {@link PriceUpdater#fromEnvironment()}. */
public interface MarketDataProvider {

    String name();

    /** Prices as they were on their day, not adjusted for splits. The splits come separately. */
    PriceUpdate fetch(PriceRequest request) throws IOException, InterruptedException, LimitReachedException;

    /** The company's logo as a PNG, or null when there is none. */
    byte[] fetchLogo(String symbol) throws IOException, InterruptedException;

    /** Nothing more can be asked today. */
    class LimitReachedException extends Exception {}
}
