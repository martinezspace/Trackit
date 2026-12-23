package com.trackit.bankaccountservice.category;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//Finds the owner's name in the other party of a transaction. Banks write it in any order and letter case, with or
//without Polish letters, and sometimes with a second name or an address after it.
final class OwnName {

    private OwnName() {
    }

    static Set<Set<String>> of(Collection<String> owners) {
        return owners.stream().filter(Objects::nonNull).map(OwnName::words)
                //A single word, such as a surname, would fit relatives too
                .filter(words -> words.size() >= 2).collect(Collectors.toSet());
    }

    //Either one can have more words than the other: a second name, or an address
    static boolean isIn(String party, Set<Set<String>> owners) {
        if (party == null || owners.isEmpty()) return false;
        Set<String> words = words(party);
        return words.size() >= 2 && owners.stream().anyMatch(owner -> words.containsAll(owner) || owner.containsAll(words));
    }

    private static Set<String> words(String name) {
        String plain = Normalizer.normalize(name.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return Stream.of(plain.split("[^\\p{L}]+")).filter(word -> word.length() > 1).collect(Collectors.toSet());
    }
}
