package com.trackit.investmentservice.csv;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds what a broker booked and then took back, often to book it again with the right amount. The two rows are alike
 * but for the sign, and leave nothing behind, so neither is imported.
 */
final class TakenBack {

    static final String REASON = "It was taken back later, or takes something back, so together they change nothing";

    //What has to be the same on both rows is in the key
    record Entry(int rowNumber, String key, BigDecimal amount) {
    }

    private TakenBack() {
    }

    static Set<Integer> rows(List<Entry> entries) {
        Map<String, Deque<Integer>> open = new HashMap<>();
        Set<Integer> found = new HashSet<>();
        for (Entry entry : entries) {
            if (entry.amount().signum() == 0) continue;
            String key = entry.key() + '\u001f';
            Deque<Integer> opposite = open.get(key + entry.amount().negate().stripTrailingZeros().toPlainString());
            if (opposite != null && !opposite.isEmpty()) {
                found.add(opposite.pop());
                found.add(entry.rowNumber());
            } else {
                open.computeIfAbsent(key + entry.amount().stripTrailingZeros().toPlainString(), each -> new ArrayDeque<>())
                        .push(entry.rowNumber());
            }
        }
        return found;
    }
}
