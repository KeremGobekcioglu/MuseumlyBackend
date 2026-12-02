package com.kg.museumly.backend.parser;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

public class ClevelandJsonMapperTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode node(String json) {
        return JSON.readTree(json);
    }

    private static String record(String licence, String department, String width) {
        return """
            {"id": 74228, "share_license_status": "%s", "department": "%s",
             "title": "", "creation_date": "1902",
             "creation_date_earliest": 1902, "creation_date_latest": null,
             "culture": ["France", "20th century"],
             "creators": [{"description": ""},
                          {"description": "Camille Pissarro (French, 1830–1903)"}],
             "images": {"web": {"url": "w.jpg", "width": "%s", "height": "721"},
                        "print": {"url": "p.jpg"}}}
            """.formatted(licence, department, width);
    }

    @Test
    void mapsUsableRecord() {
        ClevelandJsonRow row = ClevelandJsonMapper.toRow(node(record("CC0", "Medieval Art", "900")));

        assertEquals("74228", row.sourceId());
        assertEquals("Untitled", row.title());
        assertEquals("Camille Pissarro", row.artistDisplayName());
        assertEquals("French, 1830–1903", row.artistDisplayBio());
        assertEquals(1902, row.beginYear());
        assertNull(row.endYear());
        assertEquals("France, 20th century", row.culture());
        assertEquals(900, row.imageWidth());
        assertEquals(721, row.imageHeight());
        assertEquals("p.jpg", row.imageUrl());
    }

    @Test
    void blankWidthNullsBothSizesButKeepsRow() {
        ClevelandJsonRow row = ClevelandJsonMapper.toRow(node(record("CC0", "Medieval Art", "")));

        assertNotNull(row);
        assertNull(row.imageWidth());
        assertNull(row.imageHeight());
    }

    @Test
    void skipsNonCc0() {
        assertNull(ClevelandJsonMapper.toRow(node(record("Copyrighted", "Medieval Art", "900"))));
    }

    @Test
    void skipsDepartmentOutsideSections() {
        assertNull(ClevelandJsonMapper.toRow(node(record("CC0", "Prints", "900"))));
    }

    @Test
    void skipsRecordWithoutImages() {
        assertNull(ClevelandJsonMapper.toRow(node("""
            {"id": 1, "share_license_status": "CC0", "department": "Medieval Art", "images": {}}
            """)));
    }

    @Test
    void artistWithoutParenthesesHasNoBio() {
        ClevelandJsonMapper.Artist artist = ClevelandJsonMapper.splitArtist("Unknown Workshop");

        assertEquals("Unknown Workshop", artist.name());
        assertNull(artist.bio());
    }
}