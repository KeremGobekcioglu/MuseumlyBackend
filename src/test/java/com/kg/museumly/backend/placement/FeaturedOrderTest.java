package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class FeaturedOrderTest {

    private static RankedWork work(long id, String source, String department, String artist, int sitelinks) {
        return new RankedWork(id, source, String.valueOf(id), department, "Painting", artist, null,
                false, false, false, 0, null, "Q" + id, sitelinks);
    }

    private static List<Long> ids(List<RankedWork> works) {
        return works.stream().map(RankedWork::id).toList();
    }

    @Test
    void sortsBySitelinksThenId() {
        List<RankedWork> works = List.of(
                work(1, "cleveland", "D1", "a1", 50),
                work(2, "cleveland", "D2", "a2", 90),
                work(3, "cleveland", "D3", "a3", 70),
                work(4, "cleveland", "D4", "a4", 70));
        assertEquals(List.of(2L, 3L, 4L, 1L), ids(FeaturedOrder.order(works)));
    }

    @Test
    void sameArtistWaitsUntilFiveOthersPassed() {
        List<RankedWork> works = List.of(
                work(1, "cleveland", "D1", "X", 100),
                work(2, "cleveland", "D2", "X", 90),
                work(3, "cleveland", "D3", "a3", 80),
                work(4, "cleveland", "D4", "a4", 70),
                work(5, "cleveland", "D5", "a5", 60),
                work(6, "cleveland", "D6", "a6", 50),
                work(7, "cleveland", "D7", "a7", 40));
        assertEquals(List.of(1L, 3L, 4L, 5L, 6L, 7L, 2L), ids(FeaturedOrder.order(works)));
    }

    @Test
    void unknownArtistsAreExempt() {
        List<RankedWork> works = List.of(
                work(1, "cleveland", "D1", "Unidentified artist", 100),
                work(2, "cleveland", "D2", "Unidentified artist", 90),
                work(3, "cleveland", "D3", "Y", 80));
        assertEquals(List.of(1L, 2L, 3L), ids(FeaturedOrder.order(works)));
    }

    @Test
    void atMostThreeInARowFromOneGroup() {
        List<RankedWork> works = List.of(
                work(1, "met", "Egyptian Art", "a1", 100),
                work(2, "met", "Egyptian Art", "a2", 90),
                work(3, "met", "Egyptian Art", "a3", 80),
                work(4, "met", "Egyptian Art", "a4", 70),
                work(5, "cleveland", "Prints", "b", 10));
        assertEquals(List.of(1L, 2L, 3L, 5L, 4L), ids(FeaturedOrder.order(works)));
    }

    @Test
    void fallsBackToHighestWhenNothingFits() {
        List<RankedWork> works = List.of(
                work(1, "met", "Egyptian Art", "a1", 100),
                work(2, "met", "Egyptian Art", "a2", 90),
                work(3, "met", "Egyptian Art", "a3", 80),
                work(4, "met", "Egyptian Art", "a4", 70));
        assertEquals(List.of(1L, 2L, 3L, 4L), ids(FeaturedOrder.order(works)));
    }

    @Test
    void groupIsSectionIdOrDepartment() {
        assertEquals("asia", FeaturedOrder.groupOf(work(1, "met", "Asian Art", "a", 5)));
        assertEquals("asia", FeaturedOrder.groupOf(work(2, "cleveland", "Chinese Art", "a", 5)));
        assertEquals("greek_roman", FeaturedOrder.groupOf(work(3, "cleveland", "Greek and Roman Art", "a", 5)));
        assertEquals("The American Wing", FeaturedOrder.groupOf(work(4, "met", "The American Wing", "a", 5)));
    }
}