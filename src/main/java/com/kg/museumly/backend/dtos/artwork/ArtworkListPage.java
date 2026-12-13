package com.kg.museumly.backend.dtos.artwork;

import java.util.List;

// hasMore answers for the requested direction only. Empty page: [] and false, never an error.
public record ArtworkListPage(
        List<ListEntry> items,
        boolean hasMore
) {
}
