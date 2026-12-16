package com.kg.museumly.backend.section;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SectionTest {

    // A duplicate id would silently merge two lists.
    @Test
    void eraIdsAreUnique() {
        Set<String> ids = new HashSet<>();
        for (Era era : Era.values()) {
            assertTrue(ids.add(era.getId()), "duplicate era id " + era.getId());
        }
    }

    // A gap would hide artworks from every era list.
    @Test
    void erasHaveNoGaps() {
        Era[] eras = Era.values();
        for (int i = 1; i < eras.length; i++) {
            assertEquals(eras[i - 1].getEnd() + 1, eras[i].getBegin(),
                    eras[i].getId() + " should begin right after " + eras[i - 1].getId());
        }
    }

    // The app has 60 section–era pairs; 7 + 60 = the 67 placement lists.
    @Test
    void sectionEraPairsMatchTheApp() {
        int pairs = 0;
        for (Section section : Section.values()) {
            pairs = pairs + section.eras().size();
        }
        assertEquals(60, pairs);
    }

    // Also catches two sections sharing an id: the second would find the first.
    @Test
    void fromIdFindsEverySectionByItsOwnId() {
        for (Section section : Section.values()) {
            assertEquals(Optional.of(section), Section.fromId(section.getId()));
        }
    }

    @Test
    void fromIdIsEmptyForUnknownOrWrongCase() {
        assertTrue(Section.fromId("featured").isEmpty());
        assertTrue(Section.fromId("ASIA").isEmpty());
    }

    @Test
    void ofDepartment_findsTheSectionOrNothing() {
        assertEquals(Optional.of(Section.ASIA), Section.ofDepartment("met", "Asian Art"));
        assertEquals(Optional.of(Section.ASIA), Section.ofDepartment("cleveland", "Japanese Art"));
        assertEquals(Optional.empty(), Section.ofDepartment("met", "Drawings and Prints")); // famous-only
        assertEquals(Optional.empty(), Section.ofDepartment("met", "Japanese Art"));        // that name is Cleveland's
    }
}
