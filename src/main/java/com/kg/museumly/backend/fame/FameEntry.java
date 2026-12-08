package com.kg.museumly.backend.fame;

// One row of a fame file: the Wikidata item and how many sitelinks it has.
public record FameEntry(String qid, int sitelinks) {
}
