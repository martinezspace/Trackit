package com.trackit.tables;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a service needs to know from a file, and the words it's usually called by.
 *
 * @param fields    the first ones choose their column first
 * @param wordField the field whose words mean something, such as "Kupno"
 * @param meanings  what they can mean
 */
public record MatchRules(List<Field> fields, String wordField, List<Meaning> meanings) {

    public enum Holds { DATE, NUMBER, TEXT }

    /** @param repeatable whether several columns can be it, which are then joined */
    public record Field(String name, Holds holds, boolean repeatable, List<String> headers) {

        public static Field date(String name, String... headers) {
            return new Field(name, Holds.DATE, false, List.of(headers));
        }

        public static Field number(String name, String... headers) {
            return new Field(name, Holds.NUMBER, false, List.of(headers));
        }

        public static Field text(String name, String... headers) {
            return new Field(name, Holds.TEXT, false, List.of(headers));
        }

        public static Field texts(String name, String... headers) {
            return new Field(name, Holds.TEXT, true, List.of(headers));
        }
    }

    public record Meaning(String name, List<String> words) {

        public static Meaning of(String name, String... words) {
            return new Meaning(name, List.of(words));
        }
    }

    Optional<Field> field(String name) {
        return fields.stream().filter(field -> field.name().equals(name)).findFirst();
    }

    boolean isMeaning(String name) {
        return meanings.stream().anyMatch(meaning -> meaning.name().equals(name));
    }

    /** What a word probably means, when it says so by itself. */
    Optional<String> meaningOf(String word) {
        return meanings.stream().filter(meaning -> Words.isOneOf(word, meaning.words())).findFirst()
                .or(() -> meanings.stream().filter(meaning -> Words.hasOneOf(word, meaning.words())).findFirst())
                .map(Meaning::name);
    }

    Set<String> names(Holds holds) {
        return fields.stream().filter(field -> field.holds() == holds).map(Field::name).collect(Collectors.toSet());
    }
}
