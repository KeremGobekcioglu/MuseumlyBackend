package com.kg.museumly.backend.service;

import com.kg.museumly.backend.dtos.artwork.ArtworkListPage;
import com.kg.museumly.backend.dtos.artwork.ListEntry;
import com.kg.museumly.backend.placement.ListKeys;
import com.kg.museumly.backend.repository.ArtworkReader;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

// Paging rules for artwork lists. Empty Optional = the list was never built (the controller answers 404).
@Service
public class ArtworkListService {
    public enum Direction { AFTER, BEFORE }

    private final ArtworkReader reader;

    public ArtworkListService(ArtworkReader reader)
    {
        this.reader = reader;
    }

    public Optional<ArtworkListPage> listPage(
            String listId, Direction direction, int position, int size
    )
    {
        Optional<String> listKey = ListKeys.forList(listId);
        if(listKey.isEmpty())
        {
            return Optional.empty();
        }
        return Optional.of(page(listKey.get(), direction, position, size));
    }

    public Optional<ArtworkListPage> eraListPage(String listId, String eraId,
                                                 Direction direction, int position, int size) {
        Optional<String> listKey = ListKeys.forEraList(listId, eraId);
        if (listKey.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(page(listKey.get(), direction, position, size));
    }

    // Reads one row more than asked; that row only answers hasMore and is dropped.
    private ArtworkListPage page(
            String listKey,
            Direction direction, int position, int size)
    {
        List<ListEntry> rows;
        if(Direction.AFTER == direction)
        {
            rows = reader.readAfter(listKey, position, size + 1);
        }
        else
        {
            rows = reader.readBefore(listKey, position, size + 1);
        }
        // check exhaustion
        boolean hasMore = rows.size() > size;
        // if there are more, cut one. since we ask one more item to check exhaustion.
        List<ListEntry> items = hasMore ? rows.subList(0, size) : rows;
        // if we do ask items before position, we need to reverse the list.
        if (direction == Direction.BEFORE) {
            items = items.reversed();
        }
        return new ArtworkListPage(List.copyOf(items), hasMore);
    }
}
