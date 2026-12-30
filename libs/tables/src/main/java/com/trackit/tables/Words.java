package com.trackit.tables;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** Compares words without regard to letter case, Polish letters and what stands between them. */
final class Words {

    private Words() {
    }

    static String plain(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\d]+", " ").strip();
    }

    static boolean isOneOf(String text, List<String> words) {
        return words.stream().map(Words::plain).anyMatch(plain(text)::equals);
    }

    /** Whole words only, so that "in" isn't found in "interest". */
    static boolean hasOneOf(String text, List<String> words) {
        String around = " " + plain(text) + " ";
        return words.stream().anyMatch(word -> around.contains(" " + plain(word) + " "));
    }
}
