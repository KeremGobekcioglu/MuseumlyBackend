package com.kg.museumly.backend.placement;

/**
 * The columns the builder needs to place one artwork. Read from `artworks`;
 * a signal a museum doesn't have arrives as false / 0, never null.
 */
public record RankedWork(
        long id,
        String source,
        String sourceId,
        String department,
        String classification,
        String artistDisplayName,
        String gallery,
        boolean highlight,
        boolean timelineWork,
        boolean hasDidYouKnow,
        int exhibitionCount,
        String accessionNumber,
        String wikidataId,
        Integer sitelinks
) {
}