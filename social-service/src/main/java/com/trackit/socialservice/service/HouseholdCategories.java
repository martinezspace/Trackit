package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.client.CategoryDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//Says which categories of two people are the same one: those everyone has, and their own with the same name.
@Component
@RequiredArgsConstructor
class HouseholdCategories {

    static final String NONE = "none";
    //Before a category people named themselves, so that it can't be taken for a code
    private static final String OWN = "own:";

    private final OwnerDataClient owners;

    Map<UUID, CategoryDTO> of(UUID ownerId) {
        return withChildren(HouseholdAccounts.ask("Categories", () -> owners.categories(ownerId)))
                .collect(Collectors.toMap(CategoryDTO::id, Function.identity(), (one, same) -> one));
    }

    static String keyOf(CategoryDTO category) {
        return category == null ? NONE : keyOf(category.code(), category.name());
    }

    static String keyOf(String code, String name) {
        return code != null ? code : OWN + name.strip().toLowerCase(Locale.ROOT);
    }

    static boolean isOwn(String key) {
        return key.startsWith(OWN);
    }

    private static Stream<CategoryDTO> withChildren(Collection<CategoryDTO> categories) {
        return categories == null ? Stream.empty() : categories.stream()
                .flatMap(each -> Stream.concat(Stream.of(each), withChildren(each.children())));
    }
}
