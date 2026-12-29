package com.trackit.investmentservice.bonds;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class BondRepository {

    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;

    //Series

    public boolean isLoaded(String source) {
        return jdbcClient.sql("SELECT EXISTS (SELECT 1 FROM bond_series WHERE source = :source)")
                .param("source", source).query(Boolean.class).single();
    }

    //Adds new series and rates, and corrects earlier ones
    @Transactional
    public void saveSeries(Collection<BondSeries> all, String source) {
        jdbcTemplate.batchUpdate("""
                        INSERT INTO bond_series (series, isin, margin, interest, exchange_price, source) VALUES (?, ?, ?, ?, ?, ?)
                        ON CONFLICT (series) DO UPDATE SET isin = excluded.isin, margin = excluded.margin,
                            interest = excluded.interest, exchange_price = excluded.exchange_price, source = excluded.source
                        """,
                all, 1000, (statement, each) -> {
                    statement.setString(1, each.series());
                    statement.setString(2, each.isin());
                    statement.setBigDecimal(3, each.margin());
                    statement.setBigDecimal(4, each.interest());
                    statement.setBigDecimal(5, each.exchangePrice());
                    statement.setString(6, source);
                });
        record Rate(String series, int period, BigDecimal rate) {}
        List<Rate> rates = new ArrayList<>();
        for (BondSeries each : all) {
            for (int i = 0; i < each.rates().size(); i++) rates.add(new Rate(each.series(), i + 1, each.rates().get(i)));
        }
        jdbcTemplate.batchUpdate("""
                        INSERT INTO bond_rates (series, period, rate) VALUES (?, ?, ?)
                        ON CONFLICT (series, period) DO UPDATE SET rate = excluded.rate WHERE bond_rates.rate <> excluded.rate
                        """,
                rates, 1000, (statement, rate) -> {
                    statement.setString(1, rate.series());
                    statement.setInt(2, rate.period());
                    statement.setBigDecimal(3, rate.rate());
                });
    }

    //Those the ministry's file has
    public Map<String, BondSeries> findSeries(Collection<String> codes) {
        if (codes.isEmpty()) return Map.of();
        Map<String, List<BigDecimal>> rates = new HashMap<>();
        jdbcClient.sql("SELECT series, rate FROM bond_rates WHERE series IN (:codes) ORDER BY series, period")
                .param("codes", codes)
                .query((row, i) -> Map.entry(row.getString(1), row.getBigDecimal(2))).list()
                .forEach(rate -> rates.computeIfAbsent(rate.getKey(), code -> new ArrayList<>()).add(rate.getValue()));
        return jdbcClient.sql("SELECT * FROM bond_series WHERE series IN (:codes)").param("codes", codes)
                .query((row, i) -> new BondSeries(row.getString("series"), row.getString("isin"),
                        row.getBigDecimal("margin"), row.getBigDecimal("interest"), row.getBigDecimal("exchange_price"),
                        rates.getOrDefault(row.getString("series"), List.of())))
                .list().stream().collect(Collectors.toMap(BondSeries::series, each -> each));
    }

    //Bonds someone bought

    private record Bought(UUID instrumentId, String series, LocalDate on) {
        static Bought of(ResultSet row) throws SQLException {
            return new Bought(row.getObject("instrument_id", UUID.class), row.getString("series"),
                    row.getObject("bought_on", LocalDate.class));
        }
    }

    //Those of these instruments that are treasury bonds
    public Map<UUID, TreasuryBond> find(Collection<UUID> instrumentIds) {
        if (instrumentIds.isEmpty()) return Map.of();
        List<Bought> bought = jdbcClient.sql("SELECT * FROM treasury_bonds WHERE instrument_id IN (:ids)")
                .param("ids", instrumentIds).query((row, i) -> Bought.of(row)).list();
        Map<String, BondSeries> series = findSeries(bought.stream().map(Bought::series).collect(Collectors.toSet()));
        return bought.stream().collect(Collectors.toMap(Bought::instrumentId, each -> new TreasuryBond(
                BondKind.of(each.series()).orElseThrow(), each.on(), series.get(each.series()))));
    }

    //Two people adding the same bond at the same moment wait for each other, until the caller's transaction ends
    public Optional<UUID> findAndLock(String series, LocalDate boughtOn) {
        jdbcClient.sql("SELECT pg_advisory_xact_lock(hashtext(:key))").param("key", "treasury_bonds " + series + boughtOn)
                .query((row, i) -> true).list();
        return jdbcClient.sql("SELECT instrument_id FROM treasury_bonds WHERE series = :series AND bought_on = :on")
                .param("series", series).param("on", boughtOn).query(UUID.class).optional();
    }

    public void save(UUID instrumentId, String series, LocalDate boughtOn) {
        jdbcClient.sql("INSERT INTO treasury_bonds (instrument_id, series, bought_on) VALUES (:id, :series, :on)")
                .param("id", instrumentId).param("series", series).param("on", boughtOn).update();
    }

    //Open accounts with bonds on them, always in the same order
    public List<UUID> findAccounts() {
        return jdbcClient.sql("""
                        SELECT DISTINCT t.account_id FROM transactions t
                        JOIN treasury_bonds b ON b.instrument_id = t.instrument_id
                        JOIN accounts a ON a.id = t.account_id
                        WHERE t.cancelled_at IS NULL AND a.closed_at IS NULL ORDER BY t.account_id
                        """)
                .query(UUID.class).list();
    }

    //The last day a listing has a price for
    public Optional<LocalDate> lastPriceDate(UUID listingId) {
        return Optional.ofNullable(jdbcTemplate.queryForObject(
                "SELECT max(price_date) FROM prices WHERE listing_id = ?", LocalDate.class, listingId));
    }
}
