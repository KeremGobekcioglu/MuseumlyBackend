package com.kg.museumly.backend.section;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class EraTest {

    // Also catches two eras sharing an id: the second would find the first.
    @Test
    void fromIdFindsEveryEraByItsOwnId() {
        for (Era era : Era.values()) {
            assertEquals(Optional.of(era), Era.fromId(era.getId()));
        }
    }

    @Test
    void fromIdIsEmptyForUnknownOrWrongCase() {
        assertTrue(Era.fromId("1600S").isEmpty());
        assertTrue(Era.fromId("1650s").isEmpty());
    }
}
