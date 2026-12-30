package com.trackit.socialservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(ProfileData.class)
class ProfileDataTest {

    //Every table except Flyway's own. A new one makes a test fail until it's in the export and goes with the profile.
    private static final List<String> TABLES = List.of("profiles", "settings", "shared_accounts", "follows", "blocks",
            "partnerships", "partners", "household_sharing", "household_accounts", "household_budgets", "household_budget_limits", "posts", "post_split", "comments",
            "dismissed_trades");

    @Autowired private ProfileData data;
    @Autowired private JdbcClient jdbc;

    private final UUID me = UUID.randomUUID();
    private final UUID ola = UUID.randomUUID();
    private final UUID adam = UUID.randomUUID();

    //Ola is the partner and follows back, Adam is blocked
    @BeforeEach
    void setUp() {
        List.of(me, ola, adam).forEach(this::profile);
        run("insert into follows values ('%s', '%s', 'ACCEPTED', now(), now()), ('%s', '%s', 'REQUESTED', now(), null)".formatted(me, ola, ola, me));
        run("insert into blocks values ('%s', '%s', now())".formatted(me, adam));
        UUID partnership = UUID.randomUUID();
        run("insert into partnerships values ('%s', '%s', '%s', now(), now())".formatted(partnership, ola, me));
        for (UUID each : List.of(me, ola)) {
            run("insert into partners values ('%s', '%s')".formatted(each, partnership));
            run("insert into household_sharing (partnership_id, user_id, follower_view) values ('%s', '%s', true)".formatted(partnership, each));
            run("insert into household_accounts (partnership_id, user_id, account_id, level) values ('%s', '%s', gen_random_uuid(), 'BALANCE')".formatted(partnership, each));
        }
        run("insert into household_budgets values ('%s', 'MONTH', 1, 'PLN')".formatted(partnership));
        run("insert into household_budget_limits values ('%s', 'GROCERIES', null, 500)".formatted(partnership));
        UUID mine = post(me), hers = post(ola);
        run("insert into comments (id, post_id, author_id, body, written_at) values (gen_random_uuid(), '%s', '%s', 'From Ola', now()), (gen_random_uuid(), '%s', '%s', 'From me', now()), (gen_random_uuid(), '%s', '%s', 'Her own', now())"
                .formatted(mine, ola, hers, me, hers, ola));
    }

    @Test
    void everyTable_isKnown() {
        assertThat(jdbc.sql("select table_name from information_schema.tables where table_schema = 'public' and table_name <> 'flyway_schema_history'")
                .query(String.class).list()).containsExactlyInAnyOrderElementsOf(TABLES);
    }

    @Test
    void delete_leavesNothingThatNamesTheUser_andKeepsWhatOthersHave() {
        data.delete(me);

        List<Map<String, Object>> ids = jdbc.sql("select table_name, column_name from information_schema.columns where table_schema = 'public' and data_type = 'uuid'")
                .query().listOfRows();
        assertThat(ids).isNotEmpty().allSatisfy(column -> assertThat(jdbc.sql("select count(*) from %s where %s = :user"
                .formatted(column.get("table_name"), column.get("column_name"))).param("user", me).query(Long.class).single())
                .as(column.toString()).isZero());
        //Ola keeps her post and her own comment, and has no partner any more
        Map<String, List<Map<String, Object>>> hers = data.export(ola);
        assertThat(hers.get("posts")).hasSize(1);
        assertThat(hers.get("comments")).extracting(row -> row.get("body")).containsExactly("Her own");
        assertThat(hers.get("household")).isEmpty();
        assertThat(hers.get("householdBudget")).isEmpty();
        assertThat(jdbc.sql("select count(*) from partners where user_id = :user").param("user", ola).query(Long.class).single()).isZero();

        //Again, as after a failure to delete the login
        data.delete(me);
    }

    @Test
    void export_hasEveryPart_andNothingOthersWrote() {
        Map<String, List<Map<String, Object>>> mine = data.export(me);

        assertThat(mine).allSatisfy((name, rows) -> assertThat(rows).as(name).hasSize(1));
        assertThat(mine.get("following").getFirst()).containsEntry("handle", handle(ola)).containsEntry("status", "ACCEPTED");
        assertThat(mine.get("followers").getFirst()).containsEntry("status", "REQUESTED");
        assertThat(mine.get("household").getFirst()).containsEntry("handle", handle(ola)).containsEntry("invitedByYou", false);
        assertThat(mine.toString()).contains("From me").doesNotContain("From Ola").doesNotContain("Her own");
    }

    @Test
    void export_isEmpty_withoutAProfile() {
        assertThat(data.export(UUID.randomUUID())).allSatisfy((name, rows) -> assertThat(rows).as(name).isEmpty());
    }

    private void profile(UUID user) {
        run("insert into profiles (user_id, handle, display_name, created_at, updated_at) values ('%s', '%s', 'Someone', now(), now())".formatted(user, handle(user)));
        run("insert into settings (user_id, share_savings_rate, share_performance, share_net_worth_growth, share_portfolio_in_posts, share_amount_saved, share_net_worth, updated_at) values ('%s', true, true, true, true, false, false, now())".formatted(user));
        run("insert into shared_accounts (user_id, account_id, shared_at) values ('%s', gen_random_uuid(), now())".formatted(user));
        run("insert into dismissed_trades (user_id, trade_id, dismissed_at) values ('%s', gen_random_uuid(), now())".formatted(user));
    }

    private static String handle(UUID user) {
        return "u" + user.toString().replace("-", "").substring(0, 20);
    }

    private UUID post(UUID author) {
        UUID id = UUID.randomUUID();
        run("insert into posts (id, author_id, trade_id, side, traded_on, instrument_id, instrument_name, body, published_at) values ('%s', '%s', gen_random_uuid(), 'BUY', '2026-12-20', gen_random_uuid(), 'Uber', 'Why I bought', now())".formatted(id, author));
        run("insert into post_split (post_id, position, name) values ('%s', 1, 'Uber')".formatted(id));
        return id;
    }

    private void run(String sql) {
        jdbc.sql(sql).update();
    }
}
