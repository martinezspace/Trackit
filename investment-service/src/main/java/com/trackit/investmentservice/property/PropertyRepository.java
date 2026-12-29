package com.trackit.investmentservice.property;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class PropertyRepository {

    private final JdbcClient jdbcClient;

    //Properties

    //In the order they were added
    public List<Property> findAll(UUID userId) {
        return jdbcClient.sql("SELECT * FROM properties WHERE user_id = :user ORDER BY created_at, id")
                .param("user", userId).query(PropertyRepository::toProperty).list();
    }

    public Optional<Property> find(UUID id, UUID userId) {
        return jdbcClient.sql("SELECT * FROM properties WHERE id = :id AND user_id = :user")
                .param("id", id).param("user", userId).query(PropertyRepository::toProperty).optional();
    }

    //Those TrackIt values, still owned and last looked up before a day. The longest waiting are first.
    public List<Property> findToEstimate(LocalDate checkedBefore) {
        return jdbcClient.sql("""
                        SELECT * FROM properties
                        WHERE estimated AND sold_on IS NULL AND (checked_on IS NULL OR checked_on < :day)
                        ORDER BY checked_on NULLS FIRST, id
                        """)
                .param("day", checkedBefore).query(PropertyRepository::toProperty).list();
    }

    //Adds it, or changes everything but its type and owner
    public void save(Property property) {
        Place place = property.place();
        jdbcClient.sql("""
                        INSERT INTO properties (id, user_id, type, name, address, north, east, area, share_pct, sold_on, estimated, checked_on)
                        VALUES (:id, :user, :type, :name, :address, :north, :east, :area, :share, :soldOn, :estimated, :checkedOn)
                        ON CONFLICT (id) DO UPDATE SET name = excluded.name, address = excluded.address,
                            north = excluded.north, east = excluded.east, area = excluded.area, share_pct = excluded.share_pct,
                            sold_on = excluded.sold_on, estimated = excluded.estimated, checked_on = excluded.checked_on
                        """)
                .param("id", property.id()).param("user", property.userId())
                .param("type", property.type().name()).param("name", property.name())
                .param("address", place == null ? null : place.address())
                .param("north", place == null ? null : place.north())
                .param("east", place == null ? null : place.east())
                .param("area", property.area()).param("share", property.sharePct()).param("soldOn", property.soldOn())
                .param("estimated", property.estimated()).param("checkedOn", property.checkedOn())
                .update();
    }

    public void delete(UUID id) {
        jdbcClient.sql("DELETE FROM property_values WHERE property_id = :id").param("id", id).update();
        jdbcClient.sql("DELETE FROM properties WHERE id = :id").param("id", id).update();
    }

    //Values

    //The oldest first
    public Map<UUID, List<PropertyValue>> findValues(Collection<UUID> propertyIds) {
        if (propertyIds.isEmpty()) return Map.of();
        record Row(UUID propertyId, PropertyValue value) {}
        return jdbcClient.sql("SELECT * FROM property_values WHERE property_id IN (:ids) ORDER BY value_date")
                .param("ids", propertyIds)
                .query((row, number) -> new Row(row.getObject("property_id", UUID.class), toValue(row))).list().stream()
                .collect(Collectors.groupingBy(Row::propertyId, Collectors.mapping(Row::value, Collectors.toList())));
    }

    //One a day, so a second one replaces the first
    public void saveValue(UUID propertyId, PropertyValue value) {
        Estimate estimate = value.estimate();
        jdbcClient.sql("""
                        INSERT INTO property_values (property_id, value_date, value, source, low, high, sales, distance, newest_sale)
                        VALUES (:id, :date, :value, :source, :low, :high, :sales, :distance, :newest)
                        ON CONFLICT (property_id, value_date) DO UPDATE SET value = excluded.value, source = excluded.source,
                            low = excluded.low, high = excluded.high, sales = excluded.sales, distance = excluded.distance,
                            newest_sale = excluded.newest_sale
                        """)
                .param("id", propertyId).param("date", value.date()).param("value", value.value())
                .param("source", value.source().name())
                .param("low", estimate == null ? null : estimate.low())
                .param("high", estimate == null ? null : estimate.high())
                .param("sales", estimate == null ? null : estimate.sales())
                .param("distance", estimate == null ? null : estimate.distance())
                .param("newest", estimate == null ? null : estimate.newestSale())
                .update();
    }

    public void deleteValue(UUID propertyId, LocalDate date) {
        jdbcClient.sql("DELETE FROM property_values WHERE property_id = :id AND value_date = :date")
                .param("id", propertyId).param("date", date).update();
    }

    public void deleteEstimates(UUID propertyId) {
        jdbcClient.sql("DELETE FROM property_values WHERE property_id = :id AND source = 'ESTIMATE'")
                .param("id", propertyId).update();
    }

    private static Property toProperty(ResultSet row, int number) throws SQLException {
        BigDecimal north = row.getBigDecimal("north");
        return new Property(row.getObject("id", UUID.class), row.getObject("user_id", UUID.class),
                PropertyType.valueOf(row.getString("type")), row.getString("name"),
                north == null ? null : new Place(row.getString("address"), north, row.getBigDecimal("east")),
                row.getBigDecimal("area"), row.getBigDecimal("share_pct"), row.getObject("sold_on", LocalDate.class),
                row.getBoolean("estimated"), row.getObject("checked_on", LocalDate.class));
    }

    private static PropertyValue toValue(ResultSet row) throws SQLException {
        PropertyValue.Source source = PropertyValue.Source.valueOf(row.getString("source"));
        Estimate estimate = source != PropertyValue.Source.ESTIMATE ? null
                : new Estimate(row.getBigDecimal("value"), row.getBigDecimal("low"), row.getBigDecimal("high"),
                        row.getInt("sales"), row.getInt("distance"), row.getObject("newest_sale", LocalDate.class));
        return new PropertyValue(row.getObject("value_date", LocalDate.class), row.getBigDecimal("value"), source, estimate);
    }
}
