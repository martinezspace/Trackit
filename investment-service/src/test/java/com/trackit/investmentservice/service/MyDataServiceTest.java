package com.trackit.investmentservice.service;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DataJpaTest
@Import(MyDataService.class)
class MyDataServiceTest {

    //Every table is one or the other. A new one makes a test fail until someone decides.
    private static final List<String> OF_A_USER = List.of("accounts", "import_batches", "import_issues", "transactions",
            "lots", "lot_sales", "user_instruments", "user_instrument_names", "import_mappings", "properties", "property_values");
    private static final List<String> OF_NOBODY = List.of("instruments", "listings", "instrument_aliases", "prices",
            "provider_symbols", "fx_rates", "stock_splits", "bond_series", "bond_rates", "treasury_bonds", "flyway_schema_history");

    @Autowired private MyDataService service;
    @Autowired private JdbcClient jdbc;
    @MockitoBean private FileStorageService files;

    private final UUID me = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private UUID instrument;

    @BeforeEach
    void setUp() {
        instrument = UUID.randomUUID();
        run("insert into instruments values ('%s', '%s', 'Uber Technologies', 'STOCK', 'US', true, now())"
                .formatted(instrument, "US" + instrument.toString().substring(0, 8)));
        run("insert into listings (id, instrument_id, ticker, currency, is_primary, created_at) values (gen_random_uuid(), '%s', 'UBER', 'USD', true, now())"
                .formatted(instrument));
        everythingOf(me);
        everythingOf(other);
    }

    @Test
    void everyTable_isKnownToBeSomeonesOrNobodys() {
        assertThat(jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'")
                .query(String.class).list())
                .containsExactlyInAnyOrderElementsOf(java.util.stream.Stream.concat(OF_A_USER.stream(), OF_NOBODY.stream()).toList());
    }

    @Test
    void deleteAll_removesEverythingOfTheUser_andNothingElse() {
        Map<String, Long> before = counts();
        assertThat(OF_A_USER).allSatisfy(table -> assertThat(before.get(table)).as(table).isEqualTo(2));

        service.deleteAll(me);

        Map<String, Long> after = counts();
        assertThat(OF_A_USER).allSatisfy(table -> assertThat(after.get(table)).as(table).isEqualTo(1));
        assertThat(jdbc.sql("select count(*) from instruments where id = :id").param("id", instrument).query(Long.class).single()).isEqualTo(1);
        assertThat(service.export(me).values()).allSatisfy(rows -> assertThat(rows).isEmpty());
        assertThat(service.export(other).values()).allSatisfy(rows -> assertThat(rows).hasSize(1));
        verify(files).deleteFile("import/" + me + "/file.csv");
        verify(files, never()).deleteFile(contains(other.toString()));

        //Again, as after a failure in another service
        service.deleteAll(me);
    }

    @Test
    void deleteAll_isRefused_whileAnImportRuns() {
        run("update import_batches set status = 'PROCESSING' where account_id in (select id from accounts where user_id = '%s')".formatted(me));

        assertThatThrownBy(() -> service.deleteAll(me)).isInstanceOf(IllegalStateException.class)
                .hasMessage(MyDataService.IMPORT_RUNNING);
        assertThat(counts().get("accounts")).isEqualTo(2);
        verify(files, never()).deleteFile(any());
    }

    @Test
    void deleteAll_keepsTheRows_whenAFileCantBeDeleted() {
        doThrow(new RuntimeException("storage is down")).when(files).deleteFile(any());

        assertThatThrownBy(() -> service.deleteAll(me)).hasMessage("storage is down");

        assertThat(counts().get("import_batches")).isEqualTo(2);
    }

    @Test
    void export_namesTheAccountAndTheShare_andKeepsEveryDigit() {
        Map<String, Object> bought = service.export(me).get("transactions").getFirst();

        assertThat(bought).containsEntry("account", "My shares").containsEntry("instrument", "Uber Technologies")
                .containsEntry("ticker", "UBER").containsEntry("type", "BUY").containsEntry("date", "2026-03-02")
                .containsEntry("quantity", "0.1234567890").containsEntry("amount", "10.5000").containsEntry("fee", null);
    }

    private Map<String, Long> counts() {
        return OF_A_USER.stream().collect(java.util.stream.Collectors.toMap(table -> table,
                table -> jdbc.sql("select count(*) from " + table).query(Long.class).single()));
    }

    private void everythingOf(UUID user) {
        UUID account = UUID.randomUUID(), batch = UUID.randomUUID(), trade = UUID.randomUUID(), lot = UUID.randomUUID();
        run("insert into accounts (id, user_id, type, broker, name, currency, created_at, updated_at) values ('%s', '%s', 'BROKERAGE', 'XTB', 'My shares', 'PLN', now(), now())"
                .formatted(account, user));
        run("insert into import_batches (id, account_id, format, filename, s3_key, status, created_at, last_progress_at) values ('%s', '%s', 'XTB_STANDARD', 'file.csv', 'import/%s/file.csv', 'COMPLETED', now(), now())"
                .formatted(batch, account, user));
        run("insert into import_issues (id, batch_id, row_number, kind, reason) values (gen_random_uuid(), '%s', 3, 'SKIPPED', 'A reason')"
                .formatted(batch));
        run("insert into transactions (id, account_id, batch_id, instrument_id, type, trade_date, quantity, price, amount, currency, created_at, updated_at) values ('%s', '%s', '%s', '%s', 'BUY', '2026-03-02', 0.123456789, 85, 10.5, 'PLN', now(), now())"
                .formatted(trade, account, batch, instrument));
        run("insert into lots (id, account_id, instrument_id, transaction_id, opened_on, quantity, remaining, currency) values ('%s', '%s', '%s', '%s', '2026-03-02', 1, 1, 'PLN')"
                .formatted(lot, account, instrument, trade));
        run("insert into lot_sales (id, account_id, instrument_id, lot_id, sale_transaction_id, sold_on, quantity, currency) values (gen_random_uuid(), '%s', '%s', '%s', '%s', '2026-03-03', 1, 'PLN')"
                .formatted(account, instrument, lot, trade));
        UUID property = UUID.randomUUID();
        run("insert into properties (id, user_id, type, name, address, north, east, area, share_pct, estimated) values ('%s', '%s', 'FLAT', 'My flat', 'Zmyślona 1, 00-001 Miasto', 486993.22, 637005.05, 50, 100, true)"
                .formatted(property, user));
        run("insert into property_values (property_id, value_date, value, source) values ('%s', '2026-03-02', 500000, 'OWN')".formatted(property));
        run("insert into import_mappings (user_id, fingerprint, mapping, updated_at) values ('%s', 'abc', '{}', now())".formatted(user));
        run("insert into user_instrument_names (id, user_id, broker, name, instrument_id) values (gen_random_uuid(), '%s', 'my broker', 'UBER', '%s')"
                .formatted(user, instrument));
        run("insert into user_instruments (id, user_id, instrument_id, type, created_at, updated_at) values (gen_random_uuid(), '%s', '%s', 'ETF', now(), now())"
                .formatted(user, instrument));
    }

    private void run(String sql) {
        jdbc.sql(sql).update();
    }
}
