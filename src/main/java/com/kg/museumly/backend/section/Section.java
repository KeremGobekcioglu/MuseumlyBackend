package com.kg.museumly.backend.section;

import java.util.*;

import static com.kg.museumly.backend.section.Department.*;

// Copy of the app's sections, with the departments each one contains and the era range
// (the app's Era.erasFor). A museum's departments are listed in turn order.
public enum Section {
    EGYPT_NEAR_EAST("egypt_near_east", Era.PREHISTORIC, Era.AD_500,
            List.of(MET_EGYPTIAN_ART, MET_ANCIENT_WEST_ASIAN_ART,
                    CLEVELAND_EGYPTIAN_AND_ANCIENT_NEAR_EASTERN_ART)),
    GREEK_ROMAN("greek_roman", Era.PREHISTORIC, Era.AD_0,
            List.of(MET_GREEK_AND_ROMAN_ART,
                    CLEVELAND_GREEK_AND_ROMAN_ART)),
    ISLAMIC("islamic", Era.AD_500, Era.Y1900,
            List.of(MET_ISLAMIC_ART,
                    CLEVELAND_ISLAMIC_ART)),
    MEDIEVAL("medieval", Era.AD_0, Era.Y1500,
            List.of(MET_MEDIEVAL_ART,
                    CLEVELAND_MEDIEVAL_ART)),
    EUROPEAN("european", Era.AD_1200, Era.Y1900,
            List.of(MET_EUROPEAN_PAINTINGS, MET_EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS,
                    CLEVELAND_EUROPEAN_PAINTING_AND_SCULPTURE, CLEVELAND_MODERN_EUROPEAN_PAINTING_AND_SCULPTURE)),
    ASIA("asia", Era.BC_2000, Era.Y2000,
            List.of(MET_ASIAN_ART,
                    CLEVELAND_CHINESE_ART, CLEVELAND_JAPANESE_ART, CLEVELAND_KOREAN_ART,
                    CLEVELAND_INDIAN_AND_SOUTHEAST_ASIAN_ART)),
    AFRICA_OCEANIA_AMERICAS("africa_oceania_americas", Era.BC_500, Era.Y1900,
            List.of(MET_ARTS_OF_AFRICA_OCEANIA_AMERICAS,
                    CLEVELAND_AFRICAN_ART, CLEVELAND_OCEANIA, CLEVELAND_ART_OF_THE_AMERICAS));

    private final String id;
    private final Era firstEra;
    private final Era lastEra;
    private final List<Department> departments;

    Section(String id, Era firstEra, Era lastEra, List<Department> departments) {
        this.id = id;
        this.firstEra = firstEra;
        this.lastEra = lastEra;
        this.departments = departments;
    }

    public String getId() {
        return id;
    }

    // Unlisted ones included.
    public List<Department> departments(Museum museum) {
        return departments.stream().filter(d -> d.getMuseum() == museum).toList();
    }

    // What the section and era lists are built from.
    public List<Department> listedDepartments(Museum museum) {
        return departments(museum).stream().filter(Department::isListed).toList();
    }

    // Every era from firstEra to lastEra, in timeline order.
    public List<Era> eras() {
        List<Era> result = new ArrayList<>();
        for (Era era : Era.values()) {
            if (era.compareTo(firstEra) >= 0 && era.compareTo(lastEra) <= 0) {
                result.add(era);
            }
        }
        return result;
    }

    // The section with this id ("asia"), or empty for an unknown one.
    public static Optional<Section> fromId(String id) {
        for (Section section : values()) {
            if (section.id.equals(id)) {
                return Optional.of(section);
            }
        }
        return Optional.empty();
    }

    // The section of a work, from its source and CSV department name. Unlisted departments count.
    // Empty for departments no section has (famous-only works, which live only in featured).
    public static Optional<Section> ofDepartment(String source, String department) {
        for (Section section : values()) {
            for (Department d : section.departments) {
                if (d.getMuseum().getSource().equals(source) && d.getCsvName().equals(department)) {
                    return Optional.of(section);
                }
            }
        }
        return Optional.empty();
    }
}
