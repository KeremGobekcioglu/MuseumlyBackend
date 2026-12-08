package com.kg.museumly.backend.parser;

// One Cleveland artwork, ready for the writer. Text fields are raw (the app cleans them).
public record ClevelandJsonRow(
        String sourceId,
        String department,
        String title,
        String artistDisplayName,
        String artistDisplayBio,
        String objectDate,
        String period,
        Integer beginYear,
        Integer endYear,
        String classification,
        String medium,
        String dimensions,
        String creditLine,
        String culture,
        String imageSmallUrl,
        String imageUrl,
        Integer imageWidth,
        Integer imageHeight,
        String description,
        String didYouKnow,
        String accessionNumber,
        String gallery,
        int exhibitionCount
) {
}