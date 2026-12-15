package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.DailyValue;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Accounts and their daily values. Plain SQL, because a sync replaces thousands of rows at once.
@Repository
@RequiredArgsConstructor
public class AccountValueRepository {

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Replaces everything known from one service with what it just returned.
    // An account it no longer returns counts as closed and keeps its history.
    @Transactional
    public void replace(UUID userId, AccountSource source, List<Account> accounts, List<DailyValue> values) {
        // Two syncs of the same user at once would mix their rows
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", row -> {}, userId.toString());

        jdbcTemplate.update("UPDATE accounts SET is_closed = true WHERE user_id = ? AND source = ?",
                userId, source.name());
        jdbcTemplate.batchUpdate("""
                INSERT INTO accounts (account_id, user_id, source, type, name, currency, is_closed)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (account_id) DO UPDATE
                SET type = excluded.type, name = excluded.name, currency = excluded.currency, is_closed = excluded.is_closed
                """, accounts, 100, (statement, account) -> {
            statement.setObject(1, account.id());
            statement.setObject(2, userId);
            statement.setString(3, source.name());
            statement.setString(4, account.type());
            statement.setString(5, account.name());
            statement.setString(6, account.currency());
            statement.setBoolean(7, account.closed());
        });

        jdbcTemplate.batchUpdate("DELETE FROM daily_values WHERE account_id = ?", accounts, 100,
                (statement, account) -> statement.setObject(1, account.id()));
        jdbcTemplate.batchUpdate("INSERT INTO daily_values (account_id, value_date, value) VALUES (?, ?, ?)",
                values, 1000, (statement, value) -> {
                    statement.setObject(1, value.accountId());
                    statement.setObject(2, value.date());
                    statement.setBigDecimal(3, value.value());
                });
    }

    public List<Account> findAccounts(UUID userId) {
        return jdbcClient.sql("""
                        SELECT account_id, user_id, source, type, name, currency, is_closed
                        FROM accounts WHERE user_id = ? ORDER BY source, name, account_id
                        """)
                .param(userId)
                .query((row, i) -> new Account(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                        AccountSource.valueOf(row.getString(3)), row.getString(4), row.getString(5),
                        row.getString(6), row.getBoolean(7)))
                .list();
    }

    public List<DailyValue> findValues(UUID userId) {
        return jdbcClient.sql("""
                        SELECT v.account_id, v.value_date, v.value
                        FROM daily_values v JOIN accounts a USING (account_id) WHERE a.user_id = ?
                        """)
                .param(userId)
                .query((row, i) -> new DailyValue(row.getObject(1, UUID.class), row.getObject(2, LocalDate.class),
                        row.getBigDecimal(3)))
                .list();
    }

    public Optional<LocalDate> findFirstDate(UUID userId) {
        return Optional.ofNullable(jdbcTemplate.queryForObject("""
                SELECT min(v.value_date) FROM daily_values v JOIN accounts a USING (account_id) WHERE a.user_id = ?
                """, LocalDate.class, userId));
    }
}
