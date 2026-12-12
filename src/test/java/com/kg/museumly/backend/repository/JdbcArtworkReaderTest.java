package com.kg.museumly.backend.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class JdbcArtworkReaderTest {

    @Test
    void titleFallsBackToObjectNameThenUntitled() {
        assertEquals("Raft Cup", JdbcArtworkReader.displayTitle("Raft Cup", "Cup"));
        assertEquals("Cup", JdbcArtworkReader.displayTitle("  ", "Cup"));
        assertEquals("Untitled", JdbcArtworkReader.displayTitle(null, null));
    }

    @Test
    void firstPartTakesTheTextBeforeTheFirstBar() {
        assertEquals("Katsushika Hokusai", JdbcArtworkReader.firstPart("Katsushika Hokusai|Nishimuraya Yohachi"));
        assertEquals("Camille Pissarro", JdbcArtworkReader.firstPart("Camille Pissarro"));
        assertNull(JdbcArtworkReader.firstPart(" |Someone"));
        assertNull(JdbcArtworkReader.firstPart(null));
    }
}