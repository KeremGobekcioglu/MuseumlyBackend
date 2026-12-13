package com.kg.museumly.backend.section;

import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class DepartmentTest {

    // Missing from every section = never listed, and nothing would fail.
    @Test
    void everyDepartmentIsInExactlyOneSection() {
        for (Department department : Department.values()) {
            int sections = 0;
            for (Section section : Section.values()) {
                sections += Collections.frequency(section.departments(department.getMuseum()), department);
            }
            assertEquals(1, sections, department.toString());
        }
    }

    // A set drops duplicates, so a repeated (museum, name) pair would lower the count.
    @Test
    void eachMuseumHasItsNamesWithoutRepeats() {
        assertEquals(9, Department.csvNames(Museum.MET).size());
        assertEquals(13, Department.csvNames(Museum.CLEVELAND).size());
        assertEquals(22, Department.values().length);
    }
}
