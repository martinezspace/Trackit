package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.PriceUpdateDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

//Plain SQL instead of JPA: thousands of rows at once, and "add or correct" in one statement
@Repository
@RequiredArgsConstructor
public class PriceUpdateRepository {

    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;

    //What was sold is asked for less often, and so is what the provider doesn't know
    //The most important ones come first, because the provider's daily limit may stop the run halfway
    public List<PriceRequest> findDue(String provider, Instant heldCheckedBefore, Instant othersCheckedBefore) {
        return jdbcClient.sql("""
                        SELECT * FROM (
                            SELECT i.id, l.ticker, i.isin, l.currency, s.symbol, s.currency AS symbol_currency, s.checked_at,
                                   (SELECT min(t.trade_date) FROM transactions t
                                    WHERE t.instrument_id = i.id AND t.cancelled_at IS NULL) AS first_trade,
                                   EXISTS (SELECT 1 FROM lots WHERE lots.instrument_id = i.id AND lots.remaining > 0)
                                       AND (s.checked_at IS NULL OR s.symbol IS NOT NULL) AS often
                            FROM instruments i
                            JOIN listings l ON l.instrument_id = i.id AND l.is_primary
                            LEFT JOIN provider_symbols s ON s.listing_id = l.id AND s.provider = :provider
                            WHERE (l.ticker IS NOT NULL OR i.isin IS NOT NULL) AND i.type <> 'TREASURY_BOND'
                        ) due
                        WHERE first_trade IS NOT NULL
                          AND (checked_at IS NULL OR checked_at < CASE WHEN often THEN CAST(:held AS timestamptz) ELSE CAST(:others AS timestamptz) END)
                        ORDER BY often DESC, checked_at NULLS FIRST, id
                        """)
                .param("provider", provider)
                .param("held", Timestamp.from(heldCheckedBefore))
                .param("others", Timestamp.from(othersCheckedBefore))
                .query((row, i) -> new PriceRequest(row.getObject("id", UUID.class), row.getString("ticker"),
                        row.getString("isin"), row.getString("currency"), row.getString("symbol"),
                        row.getString("symbol_currency"), row.getObject("first_trade", LocalDate.class)))
                .list();
    }

    //Adds new prices and corrects earlier ones of the same provider. Gives back how many changed.
    public int savePrices(UUID listingId, String provider, String currency, List<PriceUpdateDTO.Price> prices) {
        int[][] counts = jdbcTemplate.batchUpdate("""
                        INSERT INTO prices (id, listing_id, price_date, close_price, currency, source, created_at)
                        VALUES (gen_random_uuid(), ?, ?, ?, ?, ?, now())
                        ON CONFLICT (listing_id, price_date) DO UPDATE SET close_price = excluded.close_price
                        WHERE prices.source = excluded.source AND prices.currency = excluded.currency
                          AND prices.close_price <> excluded.close_price
                        """,
                prices, 1000, (statement, price) -> {
                    statement.setObject(1, listingId);
                    statement.setObject(2, price.getDate());
                    statement.setBigDecimal(3, price.getClose());
                    statement.setString(4, currency);
                    statement.setString(5, provider);
                });
        return Arrays.stream(counts).flatMapToInt(Arrays::stream).sum();
    }

    //What the provider calls these instruments. Those it doesn't know are missing.
    public Map<UUID, String> findSymbols(Collection<UUID> instrumentIds) {
        if (instrumentIds.isEmpty()) return Map.of();
        return jdbcClient.sql("""
                        SELECT l.instrument_id, s.symbol FROM provider_symbols s
                        JOIN listings l ON l.id = s.listing_id AND l.is_primary
                        WHERE s.symbol IS NOT NULL AND l.instrument_id IN (:ids)
                        """)
                .param("ids", instrumentIds)
                .query((row, i) -> Map.entry(row.getObject(1, UUID.class), row.getString(2)))
                //Not .stream() right away: it keeps the database connection until someone closes it
                .list().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public void saveSymbol(UUID listingId, String provider, String symbol, String symbolCurrency, Instant checkedAt) {
        jdbcClient.sql("""
                        INSERT INTO provider_symbols (listing_id, provider, symbol, currency, checked_at)
                        VALUES (:listing, :provider, :symbol, :currency, :checkedAt)
                        ON CONFLICT (listing_id) DO UPDATE SET provider = excluded.provider, symbol = excluded.symbol,
                            currency = excluded.currency, checked_at = excluded.checked_at
                        """)
                .param("listing", listingId)
                .param("provider", provider)
                .param("symbol", symbol)
                .param("currency", symbolCurrency)
                .param("checkedAt", Timestamp.from(checkedAt))
                .update();
    }
}
