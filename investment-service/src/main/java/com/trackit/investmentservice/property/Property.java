package com.trackit.investmentservice.property;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

//See V15__add_properties.sql for what each field means. place, area, soldOn and checkedOn can be null.
public record Property(UUID id, UUID userId, PropertyType type, String name, Place place, BigDecimal area,
                       BigDecimal sharePct, LocalDate soldOn, boolean estimated, LocalDate checkedOn) {

    public boolean canBeEstimated() {
        return type.canBeEstimated() && place != null && area != null;
    }

    public Property withEstimated(boolean estimated) {
        return new Property(id, userId, type, name, place, area, sharePct, soldOn, estimated, checkedOn);
    }

    public Property withCheckedOn(LocalDate checkedOn) {
        return new Property(id, userId, type, name, place, area, sharePct, soldOn, estimated, checkedOn);
    }
}
