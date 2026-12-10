package com.kg.museumly.backend.placement;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Deals sorted department piles into one list, museums taking turns.
 * Port of the app's ArtworkRepositoryImpl.sourcesFor (cleveland-move-decisions §4).
 */
public final class MuseumTurns {

    private MuseumTurns() {
    }

    /**
     * museums: one entry per museum in turn order (Cleveland first), each holding its
     * department piles in Section order. Empties the piles. Position = index + 1.
     */
    public static List<Long> deal(List<List<Deque<Long>>> museums, int blockSize) {
        // 0 would take nothing while piles stay full: an endless loop
        if (blockSize < 1) {
            throw new IllegalArgumentException("blockSize must be at least 1");
        }
        List<Long> order = new ArrayList<>();
        while (true) {
            List<Deque<Long>> slots = slots(museums);
            if (slots.isEmpty()) {
                return order;
            }
            for (Deque<Long> pile : slots) {
                // A pile can sit in several slots and run dry mid-pass; then it gives nothing.
                for (int i = 0; i < blockSize && !pile.isEmpty(); i++) {
                    order.add(pile.poll());
                }
            }
        }
    }

    // Same as sourcesFor: live piles only, museums alternate, a museum with fewer departments repeats them.
    static List<Deque<Long>> slots(List<List<Deque<Long>>> museums) {
        List<List<Deque<Long>>> live = new ArrayList<>();
        int longest = 0;
        for (List<Deque<Long>> piles : museums) {
            List<Deque<Long>> livePiles = new ArrayList<>();
            for (Deque<Long> pile : piles) {
                if (!pile.isEmpty()) {
                    livePiles.add(pile);
                }
            }
            live.add(livePiles);
            if (livePiles.size() > longest) {
                longest = livePiles.size();
            }
        }

        List<Deque<Long>> slots = new ArrayList<>();
        for (int round = 0; round < longest; round++) {
            for (List<Deque<Long>> livePiles : live) {
                if (livePiles.isEmpty()) {
                    continue;
                }
                slots.add(livePiles.get(round % livePiles.size()));
            }
        }
        return slots;
    }
}