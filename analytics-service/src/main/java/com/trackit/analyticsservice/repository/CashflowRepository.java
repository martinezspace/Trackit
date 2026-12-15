package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.CashflowEntry;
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
public class CashflowRepository {

    private static final String COLUMNS = "account_id, booked_on, is_income, category_id, category_name, "
            + "category_color, currency, amount, transaction_count";

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Everything these accounts had is gone afterwards, so old rows can't stay behind
    public void replace(List<UUID> accountIds, List<CashflowEntry> entries) {
        jdbcTemplate.batchUpdate("DELETE FROM daily_cashflow WHERE account_id = ?", accountIds, 100,
                (statement, accountId) -> statement.setObject(1, accountId));
        jdbcTemplate.batchUpdate("INSERT INTO daily_cashflow (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                entries, 1000, (statement, entry) -> {
                    statement.setObject(1, entry.accountId());
                    statement.setObject(2, entry.date());
                    statement.setBoolean(3, entry.income());
                    statement.setObject(4, entry.categoryId());
                    statement.setString(5, entry.categoryName());
                    statement.setString(6, entry.categoryColor());
                    statement.setString(7, entry.currency());
                    statement.setBigDecimal(8, entry.amount());
                    statement.setInt(9, entry.transactionCount());
                });
    }

    public List<CashflowEntry> find(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) return List.of();
        return jdbcClient.sql("SELECT " + COLUMNS + " FROM daily_cashflow WHERE account_id IN (:accountIds)")
                .param("accountIds", accountIds)
                .query((row, i) -> new CashflowEntry(row.getObject(1, UUID.class), row.getObject(2, LocalDate.class),
                        row.getBoolean(3), row.getObject(4, UUID.class), row.getString(5), row.getString(6),
                        row.getString(7), row.getBigDecimal(8), row.getInt(9)))
                .list();
    }
}
