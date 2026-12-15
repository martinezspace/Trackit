package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.DailyValue;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class DailyValueRepository {

    private static final String COLUMNS = "account_id, value_date, value";

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Everything these accounts had is gone afterwards, so old rows can't stay behind
    public void replace(List<UUID> accountIds, List<DailyValue> values) {
        jdbcTemplate.batchUpdate("DELETE FROM daily_values WHERE account_id = ?", accountIds, 100,
                (statement, accountId) -> statement.setObject(1, accountId));
        jdbcTemplate.batchUpdate("INSERT INTO daily_values (" + COLUMNS + ") VALUES (?, ?, ?)",
                values, 1000, (statement, value) -> {
                    statement.setObject(1, value.accountId());
                    statement.setObject(2, value.date());
                    statement.setBigDecimal(3, value.value());
                });
    }

    public List<DailyValue> find(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) return List.of();
        return jdbcClient.sql("SELECT " + COLUMNS + " FROM daily_values WHERE account_id IN (:accountIds)")
                .param("accountIds", accountIds)
                .query((row, i) -> new DailyValue(row.getObject(1, UUID.class), row.getObject(2, LocalDate.class),
                        row.getBigDecimal(3)))
                .list();
    }
}
