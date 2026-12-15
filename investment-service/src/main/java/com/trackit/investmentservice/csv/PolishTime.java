package com.trackit.investmentservice.csv;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

//Brokers write UTC, which is still yesterday in the first hour or two of a Polish day
class PolishTime {

    private static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");

    private PolishTime() {}

    static LocalDateTime fromUtc(LocalDateTime utc) {
        return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(POLAND).toLocalDateTime();
    }
}
