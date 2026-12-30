package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.connection.BankConnectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

@DataJpaTest
@Import(MyDataService.class)
class MyDataServiceTest {

    //Every table except Flyway's own holds something of a user. A new one makes a test fail until it's dealt with.
    private static final List<String> OF_A_USER = List.of("bank_connections", "bank_accounts", "categories",
            "transaction_rules", "import_batches", "import_issues", "import_mappings", "transactions", "sync_logs", "auth_states",
            "other_accounts", "not_recurring", "budget_periods", "budget_limits", "goals");

    @Autowired private MyDataService service;
    @Autowired private JdbcClient jdbc;
    @MockitoBean private BankConnectionService connections;

    private final UUID me = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private Map<String, Long> withoutAnyone;

    @BeforeEach
    void setUp() {
        withoutAnyone = counts();
        everythingOf(me);
        everythingOf(other);
    }

    @Test
    void everyTable_isKnown() {
        assertThat(jdbc.sql("select table_name from information_schema.tables where table_schema = 'public' and table_name <> 'flyway_schema_history'")
                .query(String.class).list()).containsExactlyInAnyOrderElementsOf(OF_A_USER);
    }

    @Test
    void deleteAll_removesEverythingOfTheUser_andNothingElse() {
        assertThat(OF_A_USER).allSatisfy(table -> assertThat(added(table)).as(table).isEqualTo(2));

        service.deleteAll(me);

        assertThat(OF_A_USER).allSatisfy(table -> assertThat(added(table)).as(table).isEqualTo(1));
        assertThat(service.export(me).values()).allSatisfy(rows -> assertThat(rows).isEmpty());
        assertThat(service.export(other).values()).allSatisfy(rows -> assertThat(rows).hasSize(1));

        //Again, as after a failure in another service
        service.deleteAll(me);
    }

    @Test
    void deleteAll_endsTheAccessToBanks_whileItsStillKnown() {
        doAnswer(call -> {
            assertThat(added("bank_connections")).isEqualTo(2);
            return null;
        }).when(connections).disconnectAll(me);

        service.deleteAll(me);

        verify(connections).disconnectAll(me);
    }

    @Test
    void export_hasNoAccessToTheBank_andKeepsEveryDigit() {
        Map<String, List<Map<String, Object>>> data = service.export(me);

        assertThat(data.toString()).doesNotContain("secret-session").doesNotContain("secret-state");
        assertThat(data.get("transactions").getFirst()).containsEntry("account", "Everyday").containsEntry("amount", "12.50")
                .containsEntry("date", "2026-12-02").containsEntry("category", "Parents").containsEntry("manual", false)
                .containsEntry("household", null);
    }

    private long added(String table) {
        return counts().get(table) - withoutAnyone.get(table);
    }

    private Map<String, Long> counts() {
        return OF_A_USER.stream().collect(Collectors.toMap(table -> table,
                table -> jdbc.sql("select count(*) from " + table).query(Long.class).single()));
    }

    private void everythingOf(UUID user) {
        UUID connection = UUID.randomUUID(), account = UUID.randomUUID(), category = UUID.randomUUID(), batch = UUID.randomUUID();
        run("insert into bank_connections (id, user_id, institution_id, institution_name, status, created_at, updated_at, provider, country, encrypted_session) values ('%s', '%s', 'Erste', 'Erste', 'ACTIVE', now(), now(), 'ENABLE_BANKING', 'PL', 'secret-session')"
                .formatted(connection, user));
        run("insert into auth_states (state, user_id, connection_id, expires_at) values ('secret-state-%s', '%s', '%s', now())"
                .formatted(user, user, connection));
        run("insert into bank_accounts (id, connection_id, user_id, name, display_name, currency, is_active, created_at, updated_at) values ('%s', '%s', '%s', 'Konto', 'Everyday', 'PLN', true, now(), now())"
                .formatted(account, connection, user));
        run("insert into sync_logs (id, connection_id, account_id, trigger, status, transactions_fetched, transactions_new, transactions_suggested, started_at) values (gen_random_uuid(), '%s', '%s', 'MANUAL', 'COMPLETED', 1, 1, 0, now())"
                .formatted(connection, account));
        run("insert into categories (id, user_id, name, type, is_system, sort_order, created_at) values ('%s', '%s', 'Parents', 'DEBIT', false, 1, now())"
                .formatted(category, user));
        run("insert into transaction_rules (id, user_id, name, match_field, match_pattern, category_id, priority, is_active, created_at, updated_at) values (gen_random_uuid(), '%s', 'Mum', 'PAYEE', 'Mum', '%s', 1, true, now(), now())"
                .formatted(user, category));
        run("insert into budget_periods values ('%s', 'MONTH', 10)".formatted(user));
        run("insert into budget_limits values (gen_random_uuid(), '%s', '%s', 500, 'PLN')".formatted(user, category));
        run("insert into goals (id, user_id, kind, name, target, currency, saved, created_at) values (gen_random_uuid(), '%s', 'NAMED', 'Japan', 9000, 'PLN', 10, now())"
                .formatted(user));
        run("insert into not_recurring values (gen_random_uuid(), '%s', 'kiosk', 'PLN', now())".formatted(user));
        run("insert into other_accounts values (gen_random_uuid(), '%s', '61109010140000071219812874', 'MINE', now())".formatted(user));
        run("insert into import_mappings (user_id, fingerprint, mapping, updated_at) values ('%s', 'abc', '{}', now())".formatted(user));
        run("insert into import_batches (id, user_id, account_id, format, filename, status, created_at) values ('%s', '%s', '%s', 'ERSTE_CSV', 'file.csv', 'COMPLETED', now())"
                .formatted(batch, user, account));
        run("insert into import_issues (id, batch_id, row_number, kind, reason) values (gen_random_uuid(), '%s', 3, 'FAILED', 'A reason')"
                .formatted(batch));
        run("insert into transactions (id, account_id, user_id, batch_id, amount, direction, currency, booking_date, category_id, categorization_status, is_manual, created_at, updated_at) values (gen_random_uuid(), '%s', '%s', '%s', 12.5, 'OUTBOUND', 'PLN', '2026-12-02', '%s', 'MANUAL', false, now(), now())"
                .formatted(account, user, batch, category));
    }

    private void run(String sql) {
        jdbc.sql(sql).update();
    }
}
