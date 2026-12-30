package com.trackit.tables;

import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;

/** Keeps how each user matched a file's columns, in the import_mappings table every service that uses it has. */
public class SavedMatches {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public SavedMatches(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** What the web app sent, or nothing when it only sent the file. */
    public ColumnMatch read(String text) {
        if (text == null || text.isBlank()) return ColumnMatch.NOTHING;
        try {
            return json.readValue(text, ColumnMatch.class);
        } catch (JacksonException e) {
            throw new TableException("The matched columns can't be read");
        }
    }

    public Optional<ColumnMatch> find(UUID userId, String fingerprint) {
        return jdbc.sql("select mapping from import_mappings where user_id = :user and fingerprint = :fingerprint")
                .param("user", userId).param("fingerprint", fingerprint).query(String.class).optional()
                .map(this::read);
    }

    /** The newest one replaces what was there. */
    public void save(UUID userId, MatchedFile file) {
        jdbc.sql("""
                        insert into import_mappings (user_id, fingerprint, mapping, updated_at)
                        values (:user, :fingerprint, cast(:mapping as jsonb), now())
                        on conflict (user_id, fingerprint) do update set mapping = excluded.mapping, updated_at = excluded.updated_at""")
                .param("user", userId).param("fingerprint", file.fingerprint())
                .param("mapping", json.writeValueAsString(file.match())).update();
    }
}
