package com.trackit.priceworker;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/** Fetches what investment-service needs, one instrument after another. */
public class PriceUpdater {

    private final MarketDataProvider provider;
    private final InvestmentServiceClient investments;
    private final Consumer<String> log;

    public PriceUpdater(MarketDataProvider provider, InvestmentServiceClient investments, Consumer<String> log) {
        this.provider = provider;
        this.investments = investments;
        this.log = log;
    }

    /** EODHD_API_KEY is required. The other two have defaults that match investment-service on your own machine. */
    public static PriceUpdater fromEnvironment(Consumer<String> log) {
        String apiKey = System.getenv("EODHD_API_KEY");
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("EODHD_API_KEY is missing");
        return new PriceUpdater(new EodhdProvider(apiKey),
                new InvestmentServiceClient(System.getenv().getOrDefault("INVESTMENT_SERVICE_URL", "http://localhost:8080"),
                        System.getenv().getOrDefault("INTERNAL_SERVICE_KEY", "internal-service-key")),
                log);
    }

    /** One failure doesn't stop the rest. What is missing is due again in the next run. */
    public String run() throws IOException, InterruptedException {
        List<PriceRequest> due = investments.getDue(provider.name());
        int updated = 0;
        int unknown = 0;
        int failed = 0;
        for (PriceRequest request : due) {
            String name = request.ticker() != null ? request.ticker() : request.isin();
            try {
                PriceUpdate update = provider.fetch(request);
                investments.save(update);
                if (update.symbol() == null) {
                    unknown++;
                    log.accept(name + ": not known to " + provider.name());
                } else {
                    updated++;
                    log.accept(name + ": " + update.prices().size() + " prices");
                }
            } catch (MarketDataProvider.LimitReachedException e) {
                log.accept("The daily limit of " + provider.name() + " is reached, the rest follows next time");
                break;
            } catch (IOException | RuntimeException e) {
                failed++;
                log.accept(name + ": " + e.getMessage());
            }
        }
        return "%d of %d updated, %d unknown, %d failed".formatted(updated, due.size(), unknown, failed) + updateLogos();
    }

    /** After the prices, because those find out what the provider calls a new instrument. A missing logo is no failure. */
    private String updateLogos() throws InterruptedException {
        int found = 0;
        try {
            for (LogoRequest request : investments.getDueLogos(provider.name())) {
                byte[] logo = provider.fetchLogo(request.symbol());
                investments.saveLogo(request.instrumentId(), logo);
                if (logo != null) found++;
            }
        } catch (IOException | RuntimeException e) {
            log.accept("Logos: " + e.getMessage());
        }
        return found == 0 ? "" : ", %d logos found".formatted(found);
    }
}
