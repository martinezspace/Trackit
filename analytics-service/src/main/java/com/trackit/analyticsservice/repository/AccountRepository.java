package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AccountRepository {

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Two syncs of the same user at once would mix their rows. Held until the transaction ends.
    public void lock(UUID userId) {
        jdbcTemplate.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", row -> {}, userId.toString());
    }

    // An account the service no longer returns counts as closed and keeps its history
    public void replace(UUID userId, AccountSource source, List<Account> accounts) {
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
    }

    public List<AccountSummary> find(UUID userId) {
        return jdbcClient.sql("""
                        SELECT a.account_id, a.user_id, a.source, a.type, a.name, a.currency, a.is_closed,
                               first.value_date, last.value_date, last.value
                        FROM accounts a
                        LEFT JOIN LATERAL (SELECT value_date FROM daily_values v WHERE v.account_id = a.account_id
                                           ORDER BY value_date LIMIT 1) first ON true
                        LEFT JOIN LATERAL (SELECT value_date, value FROM daily_values v WHERE v.account_id = a.account_id
                                           ORDER BY value_date DESC LIMIT 1) last ON true
                        WHERE a.user_id = ? ORDER BY a.source, a.name, a.account_id
                        """)
                .param(userId)
                .query((row, i) -> new AccountSummary(
                        new Account(row.getObject(1, UUID.class), row.getObject(2, UUID.class),
                                AccountSource.valueOf(row.getString(3)), row.getString(4), row.getString(5),
                                row.getString(6), row.getBoolean(7)),
                        row.getObject(8, LocalDate.class), row.getObject(9, LocalDate.class), row.getBigDecimal(10)))
                .list();
    }

    // The first day with any amount that may need an exchange rate
    public Optional<LocalDate> findFirstDate(UUID userId) {
        return Optional.ofNullable(jdbcClient.sql("""
                        WITH mine AS (SELECT account_id FROM accounts WHERE user_id = ?)
                        SELECT least(
                            (SELECT min(value_date) FROM daily_values JOIN mine USING (account_id)),
                            (SELECT min(booked_on) FROM daily_cashflow JOIN mine USING (account_id)),
                            (SELECT min(flow_date) FROM daily_investment_flows JOIN mine USING (account_id)))
                        """)
                .param(userId)
                .query((row, i) -> new LocalDate[]{row.getObject(1, LocalDate.class)})
                .single()[0]);
    }
}
