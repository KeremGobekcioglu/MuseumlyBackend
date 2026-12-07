package com.kg.museumly.backend.parser;

import com.kg.museumly.backend.fame.FameEntry;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

public class ClevelandJsonMapperSignalsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    // The smallest record the mapper accepts, in the given department, plus extra fields.
    private static JsonNode record(String department, String extraFields) {
        return JSON.readTree("""
                {
                  "id": 1,
                  "accession_number": "1919.1",
                  "share_license_status": "CC0",
                  "department": "%s",
                  "images": {"web": {"url": "https://example.org/a.jpg"}}
                  %s
                }
                """.formatted(department, extraFields));
    }

    private static final Map<String, FameEntry> FAMOUS = Map.of("1919.1", new FameEntry("Q1", 3));
    private static final Map<String, FameEntry> NOT_FAMOUS = Map.of("1919.1", new FameEntry("Q1", 2));

    @Test
    void signalsAreRead() {
        ClevelandJsonRow row = ClevelandJsonMapper.toRow(record("Chinese Art",
                ", \"current_location\": \"102D Pre-Roman\""
                        + ", \"exhibitions\": {\"current\": [{}], \"legacy\": [{}, {}, {}]}"));
        assertEquals("1919.1", row.accessionNumber());
        assertEquals("102D Pre-Roman", row.gallery());
        assertEquals(4, row.exhibitionCount());
    }

    @Test
    void missingFieldsGiveNullGalleryAndZeroExhibitions() {
        ClevelandJsonRow row = ClevelandJsonMapper.toRow(record("Chinese Art", ", \"current_location\": \"  \""));
        assertNull(row.gallery());
        assertEquals(0, row.exhibitionCount());
    }

    @Test
    void outsideSectionIsKeptOnlyWhenFamous() {
        JsonNode prints = record("Prints", "");
        assertNotNull(ClevelandJsonMapper.toRow(prints, FAMOUS));
        assertNull(ClevelandJsonMapper.toRow(prints, NOT_FAMOUS));  // 2 < MIN_SITELINKS
        assertNull(ClevelandJsonMapper.toRow(prints));               // no fame file
    }
}