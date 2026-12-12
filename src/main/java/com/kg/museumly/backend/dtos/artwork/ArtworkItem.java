package com.kg.museumly.backend.dtos.artwork;

// One artwork with full detail. Same shape in a list page, in /artworks and later in the daily pick.
// Never null: source, sourceId, title, imageSmallUrl. Text is raw; the app cleans Cleveland wall text.
public record ArtworkItem(
        String source,
        String sourceId,
        String title,
        String artist,
        String artistBio,
        String objectDate,
        Integer beginYear,
        String classification,
        String department,
        String medium,
        String dimensions,
        String creditLine,
        String culture,
        String period,
        String imageSmallUrl,
        String imageUrl,
        Integer imageWidth,
        Integer imageHeight,
        String description,
        String didYouKnow
) {}
