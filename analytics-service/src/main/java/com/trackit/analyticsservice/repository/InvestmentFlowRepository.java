package com.trackit.analyticsservice.repository;

import com.trackit.analyticsservice.model.InvestmentFlow;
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
public class InvestmentFlowRepository {

    private static final String COLUMNS = "account_id, flow_date, deposits, withdrawals, dividends, "
            + "interest, fees, taxes, realized_profit";

    private final JdbcTemplate jdbcTemplate;
    private final JdbcClient jdbcClient;

    // Everything these accounts had is gone afterwards, so old rows can't stay behind
    public void replace(List<UUID> accountIds, List<InvestmentFlow> flows) {
        jdbcTemplate.batchUpdate("DELETE FROM daily_investment_flows WHERE account_id = ?", accountIds, 100,
                (statement, accountId) -> statement.setObject(1, accountId));
        jdbcTemplate.batchUpdate("INSERT INTO daily_investment_flows (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                flows, 1000, (statement, flow) -> {
                    statement.setObject(1, flow.accountId());
                    statement.setObject(2, flow.date());
                    statement.setBigDecimal(3, flow.deposits());
                    statement.setBigDecimal(4, flow.withdrawals());
                    statement.setBigDecimal(5, flow.dividends());
                    statement.setBigDecimal(6, flow.interest());
                    statement.setBigDecimal(7, flow.fees());
                    statement.setBigDecimal(8, flow.taxes());
                    statement.setBigDecimal(9, flow.realizedProfit());
                });
    }

    public List<InvestmentFlow> find(Collection<UUID> accountIds) {
        if (accountIds.isEmpty()) return List.of();
        return jdbcClient.sql("SELECT " + COLUMNS + " FROM daily_investment_flows WHERE account_id IN (:accountIds)")
                .param("accountIds", accountIds)
                .query((row, i) -> new InvestmentFlow(row.getObject(1, UUID.class), row.getObject(2, LocalDate.class),
                        row.getBigDecimal(3), row.getBigDecimal(4), row.getBigDecimal(5), row.getBigDecimal(6),
                        row.getBigDecimal(7), row.getBigDecimal(8), row.getBigDecimal(9)))
                .list();
    }
}
