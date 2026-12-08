package com.kg.museumly.backend.fame;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FameFileTest {

    @TempDir
    Path tempDir;

    @Test
    void duplicateKeyKeepsTheMostSitelinks() throws IOException {
        Path csv = tempDir.resolve("fame.csv");
        Files.writeString(csv, """
                qid,met_object_id,sitelinks
                Q1,100,2
                Q2,100,7
                Q3,100,5
                Q4,200,4
                """);

        Map<String, FameEntry> entries = FameFile.read(csv, "met_object_id");

        assertEquals(2, entries.size());
        assertEquals(new FameEntry("Q2", 7), entries.get("100"));
        assertEquals(new FameEntry("Q4", 4), entries.get("200"));
    }

    @Test
    void blankKeyIsSkippedAndKeysAreStripped() throws IOException {
        Path csv = tempDir.resolve("fame.csv");
        Files.writeString(csv, """
                qid,accession_number,sitelinks
                Q1,,9
                Q2, 1916.1 ,4
                """);

        Map<String, FameEntry> entries = FameFile.read(csv, "accession_number");

        assertEquals(Map.of("1916.1", new FameEntry("Q2", 4)), entries);
    }

    @Test
    void famousStartsAtThreeSitelinks() {
        assertFalse(FameFile.isFamous(null));
        assertFalse(FameFile.isFamous(new FameEntry("Q1", 2)));
        assertTrue(FameFile.isFamous(new FameEntry("Q1", 3)));
    }
}