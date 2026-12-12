package com.kg.museumly.backend.dtos.artwork;

// A work at its place in one list. The client's next after/before is a position taken from here.
public record ListEntry(
        int position,
        ArtworkItem artworkItem
) {
}
