package com.kg.museumly.backend.section;

// The two museums, mapped to the artworks.source values.
public enum Museum {
    MET("met"),
    CLEVELAND("cleveland");

    private final String source;

    Museum(String source) {
        this.source = source;
    }

    public String getSource() {
        return source;
    }
}
