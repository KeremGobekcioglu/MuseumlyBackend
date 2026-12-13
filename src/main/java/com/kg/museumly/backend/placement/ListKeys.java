package com.kg.museumly.backend.placement;

import com.kg.museumly.backend.section.Era;
import com.kg.museumly.backend.section.Section;

import java.util.Optional;

// The one place that knows the list key format. The builder writes these keys, the endpoints read them.
public final class ListKeys {

    public static final String FEATURED = "featured";
    private static final String ERA_SEPARATOR = "@";

    private ListKeys() {
    }

    public static String section(Section section) {
        return section.getId();
    }

    public static String sectionEra(Section section, Era era) {
        return section.getId() + ERA_SEPARATOR + era.getId();
    }

    // Path → key for /artwork-lists/{listId}. Empty = never built, so 404.
    public static Optional<String> forList(String listId) {
        if (FEATURED.equals(listId)) {
            return Optional.of(FEATURED);
        }
        Optional<Section> section = Section.fromId(listId);
        if (section.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(section(section.get()));
    }

    // Path → key for /artwork-lists/{listId}/eras/{eraId}. "featured" fails at Section.fromId: it has no era lists.
    public static Optional<String> forEraList(String listId, String eraId) {
        Optional<Section> section = Section.fromId(listId);
        if (section.isEmpty()) {
            return Optional.empty();
        }
        Optional<Era> era = Era.fromId(eraId);
        if (era.isEmpty()) {
            return Optional.empty();
        }
        if (!section.get().eras().contains(era.get())) {
            return Optional.empty();
        }
        return Optional.of(sectionEra(section.get(), era.get()));
    }
}