package com.trackit.investmentservice.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything this service keeps about one user, to give to them or to remove. Instruments, prices, exchange rates and
 * splits belong to nobody, so they stay. A new table has to be added to both, and MyDataServiceTest fails until it is.
 */
@Service
@RequiredArgsConstructor
public class MyDataService {

    public static final String IMPORT_RUNNING = "An import is still running. Wait for it or stop it first.";

    private static final Logger log = LoggerFactory.getLogger(MyDataService.class);
    private static final String ACCOUNTS = "(select id from accounts where user_id = :user)";
    private static final String BATCHES = "(select id from import_batches where account_id in " + ACCOUNTS + ")";

    private final JdbcClient jdbc;
    private final FileStorageService files;

    /** Lists of rows by name. Lots and sales are left out, because they're worked out from the transactions. */
    @Transactional(readOnly = true)
    public Map<String, List<Map<String, Object>>> export(UUID userId) {
        Map<String, List<Map<String, Object>>> data = new LinkedHashMap<>();
        data.put("accounts", rows(userId, """
                select id, name, broker, type, account_number as "accountNumber", currency, notes,
                       created_at as "createdAt", closed_at as "closedAt"
                from accounts where user_id = :user order by created_at, id"""));
        data.put("transactions", rows(userId, """
                select t.id, t.account_id as "accountId", a.name as "account", a.broker, t.type,
                       t.trade_date as "date", t.trade_time as "time", i.name as "instrument", i.isin, l.ticker,
                       t.quantity, t.price, t.price_currency as "priceCurrency", t.amount, t.currency, t.fee, t.tax,
                       t.tax_currency as "taxCurrency", t.external_id as "brokerId", t.position_id as "positionId",
                       t.batch_id as "importId", t.cancelled_at as "cancelledAt"
                from transactions t
                join accounts a on a.id = t.account_id
                left join instruments i on i.id = t.instrument_id
                left join lateral (select ticker from listings where instrument_id = i.id and is_primary
                                   order by created_at limit 1) l on true
                where a.user_id = :user order by t.trade_date, t.trade_time, t.id"""));
        data.put("instrumentChanges", rows(userId, """
                select i.name as "instrument", i.isin, u.type, u.country, u.oki_tax_free as "okiTaxFree", m.name as "mergedInto",
                       u.updated_at as "changedAt"
                from user_instruments u join instruments i on i.id = u.instrument_id
                left join instruments m on m.id = u.merged_into_id
                where u.user_id = :user order by i.name, i.id"""));
        data.put("imports", rows(userId, """
                select id, account_id as "accountId", filename, format, status, new_count as "new",
                       duplicate_count as "duplicates", skipped_count as "skipped", failed_count as "failed",
                       unknown_count as "unknown", mismatch_count as "mismatches", failure_reason as "failureReason",
                       created_at as "createdAt"
                from import_batches where account_id in %s order by created_at, id""".formatted(ACCOUNTS)));
        data.put("importIssues", rows(userId, """
                select s.batch_id as "importId", s.row_number as "row", s.kind, s.reason, i.name as "instrument"
                from import_issues s left join instruments i on i.id = s.instrument_id
                where s.batch_id in %s order by s.batch_id, s.row_number, s.id""".formatted(BATCHES)));
        data.put("importMappings", rows(userId, """
                select fingerprint, mapping, updated_at as "changedAt" from import_mappings where user_id = :user
                order by updated_at, fingerprint"""));
        data.put("instrumentNames", rows(userId, """
                select n.broker, n.name, i.name as "instrument", i.isin
                from user_instrument_names n join instruments i on i.id = n.instrument_id
                where n.user_id = :user order by n.broker, n.name"""));
        data.put("properties", rows(userId, """
                select id, type, name, address, north, east, area, share_pct as "sharePct", sold_on as "soldOn", estimated,
                       checked_on as "checkedOn", created_at as "createdAt"
                from properties where user_id = :user order by created_at, id"""));
        data.put("propertyValues", rows(userId, """
                select v.property_id as "propertyId", p.name as "property", v.value_date as "date", v.value, v.source, v.low,
                       v.high, v.sales, v.distance, v.newest_sale as "newestSale"
                from property_values v join properties p on p.id = v.property_id
                where p.user_id = :user order by p.created_at, p.id, v.value_date"""));
        return data;
    }

    /** All or nothing, and doing it again when there's nothing left is fine. */
    @Transactional
    public void deleteAll(UUID userId) {
        //Locked, so that nothing can be added to an account meanwhile
        jdbc.sql("select id from accounts where user_id = :user for update").param("user", userId).query(UUID.class).list();
        if (jdbc.sql("select exists(select 1 from import_batches where status in ('PENDING', 'PROCESSING') and account_id in "
                + ACCOUNTS + ")").param("user", userId).query(Boolean.class).single()) {
            throw new IllegalStateException(IMPORT_RUNNING);
        }

        //Before the rows that name them. When one can't be deleted nothing else is, so it can be tried again.
        jdbc.sql("select s3_key from import_batches where s3_key is not null and account_id in " + ACCOUNTS)
                .param("user", userId).query(String.class).list().forEach(files::deleteFile);

        delete(userId, "lot_sales where account_id in " + ACCOUNTS);
        delete(userId, "lots where account_id in " + ACCOUNTS);
        delete(userId, "transactions where account_id in " + ACCOUNTS);
        delete(userId, "import_issues where batch_id in " + BATCHES);
        delete(userId, "import_batches where account_id in " + ACCOUNTS);
        delete(userId, "accounts where user_id = :user");
        delete(userId, "import_mappings where user_id = :user");
        delete(userId, "user_instrument_names where user_id = :user");
        delete(userId, "user_instruments where user_id = :user");
        delete(userId, "property_values where property_id in (select id from properties where user_id = :user)");
        delete(userId, "properties where user_id = :user");
        log.info("Everything of a user was deleted - user: {}", userId);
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
