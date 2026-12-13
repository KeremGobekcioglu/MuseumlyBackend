package com.kg.museumly.backend.service;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.dtos.artwork.ArtworkListPage;
import com.kg.museumly.backend.dtos.artwork.ListEntry;
import com.kg.museumly.backend.repository.ArtworkReader;
import com.kg.museumly.backend.service.ArtworkListService.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ArtworkListServiceTest {
    // Returns the rows it was given and remembers how it was called.
    private static final class FakeReader implements ArtworkReader {
        List<ListEntry> rows = List.of();
        String lastCall;
        String lastKey;
        int lastPosition;
        int lastLimit;

        @Override
        public List<ListEntry> readAfter(String listKey, int after, int limit) {
            remember("after", listKey, after, limit);
            return rows;
        }

        @Override
        public List<ListEntry> readBefore(String listKey, int before, int limit) {
            remember("before", listKey, before, limit);
            return rows;
        }

        @Override
        public Optional<ArtworkItem> find(String source, String sourceId) {
            return Optional.empty();
        }

        private void remember(String call, String key, int position, int limit) {
            lastCall = call;
            lastKey = key;
            lastPosition = position;
            lastLimit = limit;
        }
    }
    private final FakeReader reader = new FakeReader();

    private final ArtworkListService service = new ArtworkListService(reader);

    // Paging only looks at positions, so the artwork can stay null here.
    private static List<ListEntry> entries(int... positions) {
        List<ListEntry> result = new ArrayList<>();
        for (int position : positions) {
            result.add(new ListEntry(position, null));
        }
        return result;
    }

    private static List<Integer> positions(ArtworkListPage page) {
        List<Integer> result = new ArrayList<>();
        for (ListEntry entry : page.items()) {
            result.add(entry.position());
        }
        return result;
    }

    @Test
    void afterReadsOneExtraRowAndDropsIt() {
        reader.rows = entries(4, 5, 6, 7);
        ArtworkListPage page = service.listPage("asia", Direction.AFTER, 3, 3).orElseThrow();

        assertEquals(List.of(4, 5, 6), positions(page));
        assertTrue(page.hasMore());
        assertEquals("after", reader.lastCall);
        assertEquals("asia", reader.lastKey);
        assertEquals(3, reader.lastPosition);
        assertEquals(4, reader.lastLimit);
    }
    @Test
    void shortPageHasNoMore() {
        reader.rows = entries(4, 5);
        ArtworkListPage page = service.listPage("asia", Direction.AFTER, 3, 3).orElseThrow();

        assertEquals(List.of(4, 5), positions(page));
        assertFalse(page.hasMore());
    }

    @Test
    void beforeDropsTheFarthestRowAndReturnsListOrder() {
        reader.rows = entries(40, 39, 38, 37);
        ArtworkListPage page = service.listPage("asia", Direction.BEFORE, 41, 3).orElseThrow();

        assertEquals(List.of(38, 39, 40), positions(page));
        assertTrue(page.hasMore());
        assertEquals("before", reader.lastCall);
    }

    @Test
    void eraListAsksForItsOwnKey() {
        service.eraListPage("asia", "1600s", Direction.AFTER, 0, 20);
        assertEquals("asia@1600s", reader.lastKey);
    }

    @Test
    void builtButEmptyListIsAnEmptyPage() {
        ArtworkListPage page = service.eraListPage("asia", "2000s", Direction.AFTER, 0, 20).orElseThrow();

        assertTrue(page.items().isEmpty());
        assertFalse(page.hasMore());
    }

    @Test
    void unknownListIsEmptyAndNeverReachesTheReader() {
        assertTrue(service.listPage("modern", Direction.AFTER, 0, 20).isEmpty());
        assertTrue(service.eraListPage("featured", "1600s", Direction.AFTER, 0, 20).isEmpty());
        assertNull(reader.lastCall);
    }
}
