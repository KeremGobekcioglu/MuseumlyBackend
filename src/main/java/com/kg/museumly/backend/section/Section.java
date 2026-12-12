package com.kg.museumly.backend.section;

import com.kg.museumly.backend.met.MetDepartment;

import java.util.*;

// Copy of the app's sections, with the departments each museum contributes and the era range
// (the app's Era.erasFor). Department list order is the turn order inside a museum.
public enum Section {
    EGYPT_NEAR_EAST("egypt_near_east", Era.PREHISTORIC, Era.AD_500,
            List.of(MetDepartment.EGYPTIAN_ART, MetDepartment.ANCIENT_WEST_ASIAN_ART),
            List.of("Egyptian and Ancient Near Eastern Art")),
    GREEK_ROMAN("greek_roman", Era.PREHISTORIC, Era.AD_0,
            List.of(MetDepartment.GREEK_AND_ROMAN_ART),
            List.of("Greek and Roman Art")),
    ISLAMIC("islamic", Era.AD_500, Era.Y1900,
            List.of(MetDepartment.ISLAMIC_ART),
            List.of("Islamic Art")),
    MEDIEVAL("medieval", Era.AD_0, Era.Y1500,
            List.of(MetDepartment.MEDIEVAL_ART),
            List.of("Medieval Art")),
    EUROPEAN("european", Era.AD_1200, Era.Y1900,
            List.of(MetDepartment.EUROPEAN_PAINTINGS, MetDepartment.EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS),
            List.of("European Painting and Sculpture", "Modern European Painting and Sculpture")),
    ASIA("asia", Era.BC_2000, Era.Y2000,
            List.of(MetDepartment.ASIAN_ART),
            List.of("Chinese Art", "Japanese Art", "Korean Art", "Indian and Southeast Asian Art")),
    AFRICA_OCEANIA_AMERICAS("africa_oceania_americas", Era.BC_500, Era.Y1900,
            List.of(MetDepartment.ARTS_OF_AFRICA_OCEANIA_AMERICAS),
            List.of("African Art", "Oceania", "Art of the Americas"));

    private final String id;
    private final Era firstEra;
    private final Era lastEra;
    private final List<MetDepartment> metDepartments;
    private final List<String> clevelandDepartments;

    Section(String id, Era firstEra, Era lastEra,
            List<MetDepartment> metDepartments, List<String> clevelandDepartments) {
        this.id = id;
        this.firstEra = firstEra;
        this.lastEra = lastEra;
        this.metDepartments = metDepartments;
        this.clevelandDepartments = clevelandDepartments;
    }

    public String getId() {
        return id;
    }

    public List<MetDepartment> getMetDepartments() {
        return metDepartments;
    }

    public List<String> getClevelandDepartments() {
        return clevelandDepartments;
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

    public static Set<String> clevelandDepartmentNames() {
        Set<String> result = new HashSet<>();
        for (Section section : values()) {
            result.addAll(section.clevelandDepartments);
        }
        return Set.copyOf(result);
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
}
