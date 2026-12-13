package com.kg.museumly.backend.placement;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListKeysTest {

    @Test
    void listPathsResolveToTheBuiltKeys() {
        assertEquals(Optional.of("featured"), ListKeys.forList("featured"));
        assertEquals(Optional.of("asia"), ListKeys.forList("asia"));
        assertEquals(Optional.of("asia@1600s"), ListKeys.forEraList("asia", "1600s"));
    }

    // Built but empty on the server: still a key, so the endpoint answers 200 with an empty page.
    @Test
    void emptyBuiltListStillResolves() {
        assertEquals(Optional.of("asia@2000s"), ListKeys.forEraList("asia", "2000s"));
    }

    @Test
    void listsThatWereNeverBuiltAreEmpty() {
        assertTrue(ListKeys.forList("modern").isEmpty());
        assertTrue(ListKeys.forEraList("modern", "1600s").isEmpty());
        assertTrue(ListKeys.forEraList("asia", "1650s").isEmpty());
        assertTrue(ListKeys.forEraList("featured", "1600s").isEmpty());
        assertTrue(ListKeys.forEraList("egypt_near_east", "1800s").isEmpty());
    }
}