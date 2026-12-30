package com.trackit.tables;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One cell of a file.
 *
 * @param text   as it's shown to the user, empty when there's nothing
 * @param number what Excel says the number is, so that it doesn't have to be read from the text. Null otherwise.
 * @param time   the same for a date
 */
public record Cell(String text, BigDecimal number, LocalDateTime time) {

    static final Cell EMPTY = new Cell("", null, null);

    static Cell of(String text) {
        String stripped = text.replace('\u00a0', ' ').strip();
        return stripped.isEmpty() ? EMPTY : new Cell(stripped, null, null);
    }

    public boolean isEmpty() {
        return text.isEmpty();
    }
}
