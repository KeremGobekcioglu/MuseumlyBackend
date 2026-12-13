package com.kg.museumly.backend.section;

import java.util.HashSet;
import java.util.Set;

// Every department of both museums. csvName must match artworks.department exactly.
// listed = false takes it out of the section and era lists only (not featured, not import).
// Valid before release only: placements are never rebuilt afterwards.
public enum Department {
    MET_EGYPTIAN_ART(Museum.MET, "Egyptian Art", true),
    MET_ANCIENT_WEST_ASIAN_ART(Museum.MET, "Ancient West Asian Art", true),
    MET_GREEK_AND_ROMAN_ART(Museum.MET, "Greek and Roman Art", true),
    MET_ISLAMIC_ART(Museum.MET, "Islamic Art", true),
    MET_MEDIEVAL_ART(Museum.MET, "Medieval Art", true),
    MET_EUROPEAN_PAINTINGS(Museum.MET, "European Paintings", true),
    MET_EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS(Museum.MET, "European Sculpture and Decorative Arts", true),
    MET_ASIAN_ART(Museum.MET, "Asian Art", true),
    MET_ARTS_OF_AFRICA_OCEANIA_AMERICAS(Museum.MET, "Arts of Africa, Oceania, and the Americas", true),

    CLEVELAND_EGYPTIAN_AND_ANCIENT_NEAR_EASTERN_ART(Museum.CLEVELAND, "Egyptian and Ancient Near Eastern Art", true),
    CLEVELAND_GREEK_AND_ROMAN_ART(Museum.CLEVELAND, "Greek and Roman Art", true),
    CLEVELAND_ISLAMIC_ART(Museum.CLEVELAND, "Islamic Art", true),
    CLEVELAND_MEDIEVAL_ART(Museum.CLEVELAND, "Medieval Art", true),
    CLEVELAND_EUROPEAN_PAINTING_AND_SCULPTURE(Museum.CLEVELAND, "European Painting and Sculpture", true),
    CLEVELAND_MODERN_EUROPEAN_PAINTING_AND_SCULPTURE(Museum.CLEVELAND, "Modern European Painting and Sculpture", true),
    CLEVELAND_CHINESE_ART(Museum.CLEVELAND, "Chinese Art", true),
    CLEVELAND_JAPANESE_ART(Museum.CLEVELAND, "Japanese Art", true),
    CLEVELAND_KOREAN_ART(Museum.CLEVELAND, "Korean Art", true),
    CLEVELAND_INDIAN_AND_SOUTHEAST_ASIAN_ART(Museum.CLEVELAND, "Indian and Southeast Asian Art", true),
    CLEVELAND_AFRICAN_ART(Museum.CLEVELAND, "African Art", true),
    CLEVELAND_OCEANIA(Museum.CLEVELAND, "Oceania", true),
    CLEVELAND_ART_OF_THE_AMERICAS(Museum.CLEVELAND, "Art of the Americas", true);

    private final Museum museum;
    private final String csvName;
    private final boolean listed;

    Department(Museum museum, String csvName, boolean listed) {
        this.museum = museum;
        this.csvName = csvName;
        this.listed = listed;
    }

    public Museum getMuseum() {
        return museum;
    }

    public String getCsvName() {
        return csvName;
    }

    public boolean isListed() {
        return listed;
    }

    // All of a museum's names, unlisted ones included: what the importers keep.
    public static Set<String> csvNames(Museum museum) {
        Set<String> result = new HashSet<>();
        for (Department department : values()) {
            if (department.museum == museum) {
                result.add(department.csvName);
            }
        }
        return Set.copyOf(result);
    }
}
