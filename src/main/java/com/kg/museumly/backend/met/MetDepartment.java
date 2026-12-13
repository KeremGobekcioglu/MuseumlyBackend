package com.kg.museumly.backend.met;

import java.util.HashSet;
import java.util.Set;

public enum MetDepartment {
    ANCIENT_WEST_ASIAN_ART("Ancient West Asian Art"),
    ARTS_OF_AFRICA_OCEANIA_AMERICAS("Arts of Africa, Oceania, and the Americas"),
    ASIAN_ART("Asian Art"),
    EGYPTIAN_ART("Egyptian Art"),
    EUROPEAN_PAINTINGS("European Paintings"),
    EUROPEAN_SCULPTURE_AND_DECORATIVE_ARTS("European Sculpture and Decorative Arts"),
    GREEK_AND_ROMAN_ART("Greek and Roman Art"),
    ISLAMIC_ART("Islamic Art"),
    MEDIEVAL_ART("Medieval Art");

    private final String csvName;

    MetDepartment(String csvName) {
        this.csvName = csvName;
    }
    public String getCsvName()
    {
        return csvName;
    }

    public static Set<String> csvNames()
    {
        Set<String> result = new HashSet<>();
        for(MetDepartment metDepartment : values())
        {
            result.add(metDepartment.csvName);
        }
        return Set.copyOf(result);
    }
}
