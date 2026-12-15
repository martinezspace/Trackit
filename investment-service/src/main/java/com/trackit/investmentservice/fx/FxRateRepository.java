package com.trackit.investmentservice.fx;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

//Plain SQL instead of JPA: thousands of rows at once, and "skip what is already there" in one statement
@Repository
@RequiredArgsConstructor
public class FxRateRepository {

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    public void saveNew(List<FxRate> rates) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO fx_rates (currency, rate_date, pln_rate) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                rates, 1000, (statement, rate) -> {
                    statement.setString(1, rate.currency());
                    statement.setObject(2, rate.date());
                    statement.setBigDecimal(3, rate.plnRate());
                });
    }

    public List<FxRate> find(Collection<String> currencies) {
        if (currencies.isEmpty()) return List.of();
        return jdbcClient.sql("SELECT currency, rate_date, pln_rate FROM fx_rates WHERE currency IN (:currencies)")
                .param("currencies", currencies)
                .query((row, i) -> new FxRate(row.getString(1), row.getObject(2, LocalDate.class), row.getBigDecimal(3)))
                .list();
    }

    public List<FxRate> findSince(LocalDate date) {
        return jdbcClient.sql("SELECT currency, rate_date, pln_rate FROM fx_rates WHERE rate_date >= :date ORDER BY rate_date")
                .param("date", date)
                .query((row, i) -> new FxRate(row.getString(1), row.getObject(2, LocalDate.class), row.getBigDecimal(3)))
                .list();
    }

    public Optional<LocalDate> findFirstDate() {
        return findDate("SELECT min(rate_date) FROM fx_rates");
    }

    public Optional<LocalDate> findLastDate() {
        return findDate("SELECT max(rate_date) FROM fx_rates");
    }

    private Optional<LocalDate> findDate(String sql) {
        return Optional.ofNullable(jdbcTemplate.queryForObject(sql, LocalDate.class));
    }
}
