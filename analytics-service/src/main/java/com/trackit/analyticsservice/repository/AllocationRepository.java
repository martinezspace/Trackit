package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.Allocation;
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
public class AllocationRepository {

    private static final String COLUMNS = "account_id, instrument_id, instrument_name, instrument_type, "
            + "country, currency, price_date, value";

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Everything these accounts had is gone afterwards, so old rows can't stay behind
    public void replace(List<UUID> accountIds, List<Allocation> allocations) {
        jdbcTemplate.batchUpdate("DELETE FROM allocations WHERE account_id = ?", accountIds, 100,
                (statement, accountId) -> statement.setObject(1, accountId));
        jdbcTemplate.batchUpdate("INSERT INTO allocations (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                allocations, 1000, (statement, allocation) -> {
                    statement.setObject(1, allocation.accountId());
                    statement.setObject(2, allocation.instrumentId());
                    statement.setString(3, allocation.instrumentName());
                    statement.setString(4, allocation.instrumentType());
                    statement.setString(5, allocation.country());
                    statement.setString(6, allocation.currency());
                    statement.setObject(7, allocation.priceDate());
                    statement.setBigDecimal(8, allocation.value());
                });
    }

    public List<Allocation> find(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) return List.of();
        return jdbcClient.sql("SELECT " + COLUMNS + " FROM allocations WHERE account_id IN (:accountIds)")
                .param("accountIds", accountIds)
                .query((row, i) -> new Allocation(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                        row.getString(3), row.getString(4), row.getString(5), row.getString(6),
                        row.getObject(7, LocalDate.class), row.getBigDecimal(8)))
                .list();
    }
}
