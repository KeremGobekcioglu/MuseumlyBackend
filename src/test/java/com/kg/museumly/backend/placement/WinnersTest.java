package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class WinnersTest {

    @Test
    void metBeatsCleveland() {
        List<RankedWork> melencolia = List.of(
                row(10, "cleveland", "5", "1934.1", "Q1"),
                row(11, "met", "336228", "43.106.1", "Q1"));
        assertEquals(Set.of(11L), Winners.pick(melencolia));
    }

    @Test
    void shortestAccessionNumberIsTheMainPiece() {
        List<RankedWork> apollo = List.of(
                row(20, "cleveland", "7", "2004.30.a", "Q2"),
                row(21, "cleveland", "8", "2004.30", "Q2"));
        assertEquals(Set.of(21L), Winners.pick(apollo));
    }

    @Test
    void sourceIdComparesAsANumber() {
        // As text "100" < "99"; as numbers 99 wins.
        List<RankedWork> rows = List.of(
                row(30, "met", "100", "x.1", "Q3"),
                row(31, "met", "99", "y.1", "Q3"));
        assertEquals(Set.of(31L), Winners.pick(rows));
    }

    @Test
    void oneWinnerPerItem() {
        List<RankedWork> rows = List.of(
                row(10, "cleveland", "5", "1934.1", "Q1"),
                row(11, "met", "336228", "43.106.1", "Q1"),
                row(21, "cleveland", "8", "2004.30", "Q2"));
        assertEquals(Set.of(11L, 21L), Winners.pick(rows));
    }

    private static RankedWork row(long id, String source, String sourceId, String accession, String qid) {
        return new RankedWork(id, source, sourceId, "dept", "Print", null, null,
                false, false, false, 0, accession, qid, 30);
    }
}