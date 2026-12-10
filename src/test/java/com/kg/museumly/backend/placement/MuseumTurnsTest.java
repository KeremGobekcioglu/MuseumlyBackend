package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MuseumTurnsTest {

    @Test
    void museumsTakeTurnsAndDepartmentsRotate() {
        // Cleveland: Chinese [1 2 3], Japanese [4]. Met: dept 6 [11..15]. Block of 2.
        List<Deque<Long>> cleveland = List.of(pile(1L, 2L, 3L), pile(4L));
        List<Deque<Long>> met = List.of(pile(11L, 12L, 13L, 14L, 15L));

        List<Long> order = MuseumTurns.deal(List.of(cleveland, met), 2);

        // Chinese, Met, Japanese (only 1 left), Met, Chinese, Met
        assertEquals(List.of(1L, 2L, 11L, 12L, 4L, 13L, 14L, 3L, 15L), order);
    }

    @Test
    void museumThatRunsOutIsSkipped() {
        // Cleveland: one work. Met: dept 10 [11 12 13], dept 3 [21 22]. Block of 2.
        List<Deque<Long>> cleveland = List.of(pile(1L));
        List<Deque<Long>> met = List.of(pile(11L, 12L, 13L), pile(21L, 22L));

        List<Long> order = MuseumTurns.deal(List.of(cleveland, met), 2);

        // After Cleveland is empty, Met's departments keep taking turns on their own.
        assertEquals(List.of(1L, 11L, 12L, 21L, 22L, 13L), order);
    }

    private static Deque<Long> pile(Long... ids) {
        return new ArrayDeque<>(List.of(ids));
    }
}