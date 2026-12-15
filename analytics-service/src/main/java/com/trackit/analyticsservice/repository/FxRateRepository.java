package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.model.FxRates;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class FxRateRepository {

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // All or nothing, because a run with a gap would look complete
    @Transactional
    public void saveNew(List<FxRate> rates) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO fx_rates (currency, rate_date, pln_rate) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                rates, 1000, (statement, rate) -> {
                    statement.setString(1, rate.currency());
                    statement.setObject(2, rate.date());
                    statement.setBigDecimal(3, rate.plnRate());
                });
    }

    public FxRates load(Collection<String> currencies) {
        if (currencies.isEmpty()) return new FxRates(List.of());
        return new FxRates(jdbcClient
                .sql("SELECT currency, rate_date, pln_rate FROM fx_rates WHERE currency IN (:currencies)")
                .param("currencies", currencies)
                .query((row, i) -> new FxRate(row.getString(1), row.getObject(2, LocalDate.class), row.getBigDecimal(3)))
                .list());
    }

    public Optional<LocalDate> findFirstDate() {
        return Optional.ofNullable(jdbcTemplate.queryForObject("SELECT min(rate_date) FROM fx_rates", LocalDate.class));
    }

    public Optional<LocalDate> findLastDate() {
        return Optional.ofNullable(jdbcTemplate.queryForObject("SELECT max(rate_date) FROM fx_rates", LocalDate.class));
    }
}
