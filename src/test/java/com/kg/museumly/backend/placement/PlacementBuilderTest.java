package com.kg.museumly.backend.placement;

import com.kg.museumly.backend.section.Section;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PlacementBuilderTest {

    private static RankedWork row(long id, String source, String department, Integer sitelinks) {
        return new RankedWork(id, source, String.valueOf(id), department, "Painting", "a" + id, null,
                false, false, false, 0, null, sitelinks == null ? null : "Q" + id, sitelinks);
    }

    @Test
    void clevelandFirstThenTwentyEachTurn() {
        List<RankedWork> rows = new ArrayList<>();
        Map<Long, String> sourceOf = new HashMap<>();
        for (long i = 1; i <= 25; i++) {
            rows.add(row(i, "cleveland", "Greek and Roman Art", null));
            sourceOf.put(i, "cleveland");
            rows.add(row(100 + i, "met", "Greek and Roman Art", null));
            sourceOf.put(100 + i, "met");
        }

        List<Long> order = PlacementBuilder.sectionOrder(Section.GREEK_ROMAN, rows, Set.of());

        assertEquals(50, order.size());
        for (int i = 0; i < 50; i++) {
            String expected = (i < 20 || (i >= 40 && i < 45)) ? "cleveland" : "met";
            assertEquals(expected, sourceOf.get(order.get(i)), "position " + (i + 1));
        }
    }

    @Test
    void rowsOutsideTheSectionDepartmentsAreLeftOut() {
        List<RankedWork> rows = List.of(
                row(1, "cleveland", "Greek and Roman Art", null),
                row(2, "met", "Greek and Roman Art", null),
                row(3, "cleveland", "Prints", null),
                row(4, "met", "Asian Art", null));

        List<Long> order = PlacementBuilder.sectionOrder(Section.GREEK_ROMAN, rows, Set.of());

        assertEquals(2, order.size());
        assertFalse(order.contains(3L));
        assertFalse(order.contains(4L));
    }

    @Test
    void winnerLeadsItsPile() {
        List<RankedWork> rows = new ArrayList<>();
        for (long i = 1; i <= 5; i++) {
            rows.add(row(i, "cleveland", "Greek and Roman Art", i == 3 ? 10 : null));
        }

        List<Long> order = PlacementBuilder.sectionOrder(Section.GREEK_ROMAN, rows, Set.of(3L));

        assertEquals(3L, order.get(0));
    }

    @Test
    void featuredKeepsOnlyWinners() {
        List<RankedWork> famous = List.of(
                row(1, "met", "Drawings and Prints", 20),
                row(2, "cleveland", "Prints", 20));

        assertEquals(List.of(1L), PlacementBuilder.featuredOrder(famous, Set.of(1L)));
    }
}