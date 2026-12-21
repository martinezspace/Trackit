package com.trackit.socialservice.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

//Times are kept in the server's time zone and sent as instants. Lists go back by the time of the oldest one shown.
final class Instants {

    //Later than anything written, and still a date Postgres can store
    private static final LocalDateTime END = LocalDateTime.of(9999, 1, 1, 0, 0);

    private Instants() {}

    static String of(LocalDateTime time, Clock clock) {
        return time.atZone(clock.getZone()).toInstant().toString();
    }

    static LocalDateTime parse(String instant, Clock clock) {
        try {
            return LocalDateTime.ofInstant(Instant.parse(instant), clock.getZone());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("The request can't be read");
        }
    }

    //Where a page starts: from the newest when nothing was sent
    static LocalDateTime before(String instant, Clock clock) {
        return instant == null || instant.isBlank() ? END : parse(instant, clock);
    }
}
