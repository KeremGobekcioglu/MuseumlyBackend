package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SortPileTest {

    private static final long SEED = 42L;

    @Test
    void boringLastFamousFirstThenPoints() {
        List<RankedWork> pile = toyPile();
        List<Long> order = ids(Ranking.sortPile(pile, Set.of(2L, 3L, 4L, 7L), SEED));

        assertEquals(3L, order.get(0));                     // famous, 31 sitelinks
        assertEquals(Set.of(4L, 7L), Set.copyOf(order.subList(1, 3)));   // famous, 5 each, shuffled
        assertEquals(Set.of(1L, 5L), Set.copyOf(order.subList(3, 5)));   // 4 points each, shuffled
        assertEquals(6L, order.get(5));                     // 0 points
        assertEquals(2L, order.get(6));                     // coins: last even though famous
    }

    @Test
    void sameOrderWhateverTheInputOrder() {
        List<RankedWork> pile = toyPile();
        List<Long> first = ids(Ranking.sortPile(pile, Set.of(2L, 3L, 4L, 7L), SEED));

        List<RankedWork> reversed = new ArrayList<>(pile);
        Collections.reverse(reversed);
        List<Long> second = ids(Ranking.sortPile(reversed, Set.of(2L, 3L, 4L, 7L), SEED));

        assertEquals(first, second);
    }

    // The toy pile from the theory: ids 2, 3, 4, 7 are famous winners.
    private static List<RankedWork> toyPile() {
        return List.of(
                work(1, "Ceramics", "1", true, null),    // highlight + on display = 4
                work(2, "Coins", null, false, 12),
                work(3, "Painting", null, false, 31),
                work(4, "Painting", null, false, 5),
                work(5, "Ceramics", "1", true, null),    // 4
                work(6, "Ceramics", null, false, null),  // 0
                work(7, "Painting", null, false, 5));
    }

    private static RankedWork work(long id, String classification, String gallery,
                                   boolean highlight, Integer sitelinks) {
        return new RankedWork(id, "met", String.valueOf(id), "6", classification, null, gallery,
                highlight, false, false, 0, null, null, sitelinks);
    }

    private static List<Long> ids(List<RankedWork> works) {
        List<Long> ids = new ArrayList<>();
        for (RankedWork work : works) {
            ids.add(work.id());
        }
        return ids;
    }
}