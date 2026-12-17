package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.LogoRequestDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class InstrumentLogoRepository {

    private final JdbcClient jdbcClient;

    //Only what the provider already knows, because its logos go by the same symbol
    public List<LogoRequestDTO> findDue(String provider, Instant checkedBefore) {
        return jdbcClient.sql("""
                        SELECT l.instrument_id, s.symbol FROM provider_symbols s
                        JOIN listings l ON l.id = s.listing_id
                        LEFT JOIN instrument_logos g ON g.instrument_id = l.instrument_id
                        WHERE s.provider = :provider AND s.symbol IS NOT NULL
                          AND (g.checked_at IS NULL OR g.checked_at < :checkedBefore)
                        ORDER BY l.instrument_id
                        """)
                .param("provider", provider)
                .param("checkedBefore", Timestamp.from(checkedBefore))
                .query((row, i) -> new LogoRequestDTO(row.getString(1), row.getString(2)))
                .list();
    }

    //Without an image, only remembers that there is none. An earlier one stays.
    public void save(UUID instrumentId, byte[] image, Instant checkedAt) {
        jdbcClient.sql("""
                        INSERT INTO instrument_logos (instrument_id, image, checked_at) VALUES (:id, :image, :checkedAt)
                        ON CONFLICT (instrument_id) DO UPDATE
                        SET image = coalesce(excluded.image, instrument_logos.image), checked_at = excluded.checked_at
                        """)
                .param("id", instrumentId)
                .param("image", image, Types.BINARY)
                .param("checkedAt", Timestamp.from(checkedAt))
                .update();
    }

    public Optional<byte[]> find(UUID instrumentId) {
        return jdbcClient.sql("SELECT image FROM instrument_logos WHERE instrument_id = :id AND image IS NOT NULL")
                .param("id", instrumentId)
                .query((row, i) -> row.getBytes(1))
                .optional();
    }

    public Set<UUID> findInstrumentsWithLogo(Collection<UUID> instrumentIds) {
        if (instrumentIds.isEmpty()) return Set.of();
        return jdbcClient.sql("SELECT instrument_id FROM instrument_logos WHERE image IS NOT NULL AND instrument_id IN (:ids)")
                .param("ids", instrumentIds)
                .query((row, i) -> row.getObject(1, UUID.class))
                .set();
    }
}
