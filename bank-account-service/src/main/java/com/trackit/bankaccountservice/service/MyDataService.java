package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.connection.BankConnectionService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything this service keeps about one user, to give to them or to remove. The categories everybody has stay.
 * A new table has to be added to both, and MyDataServiceTest fails until it is.
 */
@Service
@RequiredArgsConstructor
public class MyDataService {

    private static final Logger log = LoggerFactory.getLogger(MyDataService.class);
    private static final String CONNECTIONS = "(select id from bank_connections where user_id = :user)";
    private static final String BATCHES = "(select id from import_batches where user_id = :user)";

    private final JdbcClient jdbc;
    private final BankConnectionService connections;
    private final TransactionTemplate inTransaction;

    /** Lists of rows by name. The access to a bank is left out: it's a secret, and only TrackIt can use it. */
    @Transactional(readOnly = true)
    public Map<String, List<Map<String, Object>>> export(UUID userId) {
        Map<String, List<Map<String, Object>>> data = new LinkedHashMap<>();
        data.put("accounts", rows(userId, """
                select id, connection_id as "connectionId", coalesce(display_name, name) as "name",
                       name as "nameAtTheBank", owner_name as "owner", iban, statement_key as "nameInFiles", currency, account_type as "type",
                       current_balance as "balance", available_balance as "availableBalance",
                       balance_updated_at as "balanceUpdatedAt", created_at as "createdAt", closed_on as "closedOn"
                from bank_accounts where user_id = :user order by created_at, id"""));
        data.put("transactions", rows(userId, """
                select t.id, t.account_id as "accountId", coalesce(a.display_name, a.name) as "account",
                       t.booking_date as "date", t.value_date as "valueDate", t.direction, t.amount, t.currency, t.payee,
                       t.merchant_name as "otherParty", t.counterparty_account as "otherAccount", t.description,
                       c.name as "category", t.categorization_status as "categorised", t.notes,
                       t.balance_after as "balanceAfter", t.is_household as "household", t.is_manual as "manual",
                       t.external_id as "bankId", t.batch_id as "importId",
                       t.repays_id as "paysBackPartOf", t.repayments_answered as "saidWhoPaidBack"
                from transactions t join bank_accounts a on a.id = t.account_id
                left join categories c on c.id = t.category_id
                where t.user_id = :user order by t.booking_date, t.id"""));
        data.put("categories", rows(userId, """
                select c.id, c.name, p.name as "parent", c.type, c.icon, c.color, c.created_at as "createdAt"
                from categories c left join categories p on p.id = c.parent_id
                where c.user_id = :user order by c.name, c.id"""));
        data.put("rules", rows(userId, """
                select r.id, r.name, r.match_field as "looksAt", r.match_pattern as "lookFor", r.direction,
                       r.amount_min as "amountFrom", r.amount_max as "amountTo", c.name as "category", r.priority,
                       r.is_active as "active", r.created_at as "createdAt"
                from transaction_rules r join categories c on c.id = r.category_id
                where r.user_id = :user order by r.priority, r.id"""));
        data.put("otherAccounts", rows(userId, """
                select number, answer, answered_at as "answeredAt"
                from other_accounts where user_id = :user order by answered_at, id"""));
        data.put("notRecurring", rows(userId, """
                select payee, currency, answered_at as "answeredAt"
                from not_recurring where user_id = :user order by answered_at, id"""));
        data.put("budgetPeriod", rows(userId, """
                select kind as "period", start_day as "startDay" from budget_periods where user_id = :user"""));
        data.put("budgetLimits", rows(userId, """
                select c.name as "category", l.amount, l.currency
                from budget_limits l join categories c on c.id = l.category_id
                where l.user_id = :user order by c.name, l.id"""));
        data.put("goals", rows(userId, """
                select id, kind, name, target, months, currency, due_on as "until", account_id as "accountId",
                       account_source as "accountIs", saved, created_at as "createdAt"
                from goals where user_id = :user order by created_at, id"""));
        data.put("connections", rows(userId, """
                select id, institution_name as "bank", country, status, expires_at as "consentUntil",
                       last_synced_at as "lastSyncedAt", created_at as "createdAt"
                from bank_connections where user_id = :user order by created_at, id"""));
        data.put("syncs", rows(userId, """
                select connection_id as "connectionId", trigger as "startedBy", status, transactions_fetched as "fetched",
                       transactions_new as "new", error_message as "error", started_at as "startedAt",
                       completed_at as "finishedAt"
                from sync_logs where connection_id in %s order by started_at, id""".formatted(CONNECTIONS)));
        data.put("imports", rows(userId, """
                select id, account_id as "accountId", filename, format, status, new_count as "new",
                       duplicate_count as "duplicates", failed_count as "failed", mismatch_count as "mismatches",
                       pending_count as "notSettled",
                       failure_reason as "failureReason", created_at as "createdAt"
                from import_batches where user_id = :user order by created_at, id"""));
        data.put("importMappings", rows(userId, """
                select fingerprint, mapping, updated_at as "changedAt" from import_mappings where user_id = :user
                order by updated_at, fingerprint"""));
        data.put("importIssues", rows(userId, """
                select batch_id as "importId", row_number as "row", kind, reason
                from import_issues where batch_id in %s order by batch_id, row_number, id""".formatted(BATCHES)));
        return data;
    }

    /** Doing it again when there's nothing left is fine. */
    public void deleteAll(UUID userId) {
        //First, because afterwards nobody could end the access. It waits for the bank, so not in the transaction.
        connections.disconnectAll(userId);
        inTransaction.executeWithoutResult(status -> deleteRows(userId));
        log.info("Everything of a user was deleted - user: {}", userId);
    }

    private void deleteRows(UUID userId) {
        //Locked, so that a sync that's still running can't add anything
        jdbc.sql("select id from bank_connections where user_id = :user for update").param("user", userId).query(UUID.class).list();
        jdbc.sql("select id from bank_accounts where user_id = :user for update").param("user", userId).query(UUID.class).list();

        delete(userId, "transactions where user_id = :user");
        delete(userId, "import_issues where batch_id in " + BATCHES);
        delete(userId, "import_batches where user_id = :user");
        delete(userId, "import_mappings where user_id = :user");
        delete(userId, "transaction_rules where user_id = :user");
        delete(userId, "budget_limits where user_id = :user");
        delete(userId, "budget_periods where user_id = :user");
        delete(userId, "goals where user_id = :user");
        delete(userId, "categories where user_id = :user");
        delete(userId, "other_accounts where user_id = :user");
        delete(userId, "not_recurring where user_id = :user");
        delete(userId, "sync_logs where connection_id in " + CONNECTIONS);
        delete(userId, "auth_states where user_id = :user");
        delete(userId, "bank_accounts where user_id = :user");
        delete(userId, "bank_connections where user_id = :user");
    }

    private void delete(UUID userId, String what) {
        jdbc.sql("delete from " + what).param("user", userId).update();
    }

    //As the database writes them, so that no decimal is rounded
    private List<Map<String, Object>> rows(UUID userId, String sql) {
        return jdbc.sql(sql).param("user", userId).query((row, number) -> {
            Map<String, Object> values = new LinkedHashMap<>();
            for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                Object value = row.getObject(i);
                values.put(row.getMetaData().getColumnLabel(i),
                        value instanceof Boolean || value instanceof Integer ? value : row.getString(i));
            }
            return values;
        }).list();
    }
}
