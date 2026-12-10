package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class RankingTest {

    @Test
    void boringTypesMatchEverySpellingOnTheServer() {
        assertTrue(Ranking.isBoring("Bound Volume"));
        assertTrue(Ranking.isBoring("Coins"));
        assertTrue(Ranking.isBoring("Metalwork-Coins-Inscribed"));
        assertTrue(Ranking.isBoring("Coins-Bronze"));
        assertFalse(Ranking.isBoring("Medals and Plaquettes"));
        assertFalse(Ranking.isBoring(null));
    }

    @Test
    void artistKeySkipsPlaceholders() {
        assertEquals("Auguste Rodin", Ranking.artistKey("Auguste Rodin|Coubertin Foundry"));
        assertEquals("Li Gonglin", Ranking.artistKey("Unidentified artist|Li Gonglin"));
        assertNull(Ranking.artistKey("Unidentified artist"));
        assertNull(Ranking.artistKey("Anonymous Workshop, British"));
        assertNull(Ranking.artistKey("Unknown Copyist"));
        assertNull(Ranking.artistKey(""));
        assertNull(Ranking.artistKey(null));
    }

    @Test
    void pointsFollowTheTable() {
        // Met: highlight + timeline + on display + artist = 3 + 2 + 1 + 1
        RankedWork met = work("met", "Gallery 822", true, true, false, 0, "Vincent van Gogh");
        assertEquals(7, Ranking.points(met));

        // Cleveland: on display + did you know + 3 exhibitions, no artist = 1 + 2 + 1
        RankedWork cleveland = work("cleveland", "235B", false, false, true, 3, null);
        assertEquals(4, Ranking.points(cleveland));

        // Watson Library is not a gallery
        RankedWork library = work("met", "Watson Library", false, false, false, 0, null);
        assertEquals(0, Ranking.points(library));
    }

    private static RankedWork work(String source, String gallery, boolean highlight, boolean timeline,
                                   boolean didYouKnow, int exhibitions, String artist) {
        return new RankedWork(1L, source, "1", "dept", "Painting", artist, gallery,
                highlight, timeline, didYouKnow, exhibitions, null, null, null);
    }
}