package com.trackit.investmentservice.property;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

//Every town and village in Poland, from towns.txt, because the government's lookup can't find one by its first letters
@Component
public class Towns {

    private static final int MOST = 8;
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}");

    private record Searchable(Town town, String text) {}

    private List<Searchable> towns;

    //Those with words that begin like what was typed, also without Polish letters. The likeliest are first.
    public List<Town> find(String typed) {
        String wanted = simplify(typed);
        if (wanted.isEmpty()) return List.of();
        List<String> words = List.of(wanted.split(" "));
        return load().stream()
                .filter(each -> words.stream().allMatch(word -> each.text().startsWith(word) || each.text().contains(" " + word)))
                .sorted(Comparator.comparing((Searchable each) -> !each.text().startsWith(wanted))
                        .thenComparing(each -> !each.town().isCity())
                        .thenComparing(each -> !each.text().equals(wanted))
                        .thenComparing(each -> !each.town().isSeatOfItsCommune())
                        .thenComparing(Searchable::text)
                        .thenComparing(each -> each.town().where()))
                .limit(MOST).map(Searchable::town).toList();
    }

    //Only once someone looks for one, because most users never do
    private synchronized List<Searchable> load() {
        if (towns != null) return towns;
        List<Searchable> loaded = new ArrayList<>();
        try (BufferedReader file = new BufferedReader(new InputStreamReader(
                new ClassPathResource("towns.txt").getInputStream(), StandardCharsets.UTF_8))) {
            file.lines().filter(line -> !line.startsWith("#")).forEach(line -> {
                String[] parts = line.split(";");
                Arrays.stream(parts[3].split("\\|")).map(each -> each.split("="))
                        .map(each -> new Town(each[1], each[0], parts[2], parts[1], parts[0]))
                        .forEach(town -> loaded.add(new Searchable(town, simplify(town.name()))));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        towns = List.copyOf(loaded);
        return towns;
    }

    //"Bielsko-Biała" and "bielsko biala" are the same
    private static String simplify(String text) {
        String lower = text.toLowerCase(Locale.ROOT).replace('ł', 'l').replace('-', ' ');
        return ACCENTS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("").strip().replaceAll("\\s+", " ");
    }
}
