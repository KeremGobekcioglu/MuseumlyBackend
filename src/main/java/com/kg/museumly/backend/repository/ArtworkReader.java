package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.dtos.artwork.ListEntry;

import java.util.List;

// Reads ACCEPTED works of one list by position. The service owns paging rules; this only fetches.
public interface ArtworkReader {

    // At most limit entries with position > after, in list order.
    List<ListEntry> readAfter(String listKey, int after, int limit);

    // At most limit entries with position < before, nearest first (descending).
    List<ListEntry> readBefore(String listKey, int before, int limit);
}