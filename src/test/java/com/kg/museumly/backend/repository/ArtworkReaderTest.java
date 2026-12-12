package com.kg.museumly.backend.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ArtworkReaderTest {

    @Test
    void titleFallsBackToObjectNameThenUntitled() {
        assertEquals("Raft Cup", ArtworkReader.displayTitle("Raft Cup", "Cup"));
        assertEquals("Cup", ArtworkReader.displayTitle("  ", "Cup"));
        assertEquals("Untitled", ArtworkReader.displayTitle(null, null));
    }

    @Test
    void firstPartTakesTheTextBeforeTheFirstBar() {
        assertEquals("Katsushika Hokusai", ArtworkReader.firstPart("Katsushika Hokusai|Nishimuraya Yohachi"));
        assertEquals("Camille Pissarro", ArtworkReader.firstPart("Camille Pissarro"));
        assertNull(ArtworkReader.firstPart(" |Someone"));
        assertNull(ArtworkReader.firstPart(null));
    }
}