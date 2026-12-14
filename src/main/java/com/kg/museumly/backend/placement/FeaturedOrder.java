package com.kg.museumly.backend.placement;
import com.kg.museumly.backend.section.Museum;
import com.kg.museumly.backend.section.Section;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Order of the "featured" list: sitelinks first, then two variety rules (decisions §6).
public final class FeaturedOrder {

    static final int ARTIST_GAP = 5;   // same artist not within the last 5
    static final int MAX_RUN = 3;      // at most 3 in a row from one group

    private FeaturedOrder() {
    }
    // winners: one row per famous Wikidata item (Winners.pick). Returns a new list in featured order.
    public static List<RankedWork> order(List<RankedWork> winners)
    {
        List<RankedWork> remaining = new ArrayList<>(winners);
        remaining.sort(Comparator.comparing(RankedWork::sitelinks, Comparator.reverseOrder())
                .thenComparingLong(RankedWork::id));

        List<RankedWork> result = new ArrayList<>();
        while (!remaining.isEmpty()) {
            int pick = 0; // fallback: the highest remaining
            for (int i = 0; i < remaining.size(); i++) {
                if (fits(remaining.get(i), result)) {
                    pick = i;
                    break;
                }
            }
            result.add(remaining.remove(pick));
        }
        return result;
    }

    private static boolean fits(RankedWork work, List<RankedWork> placed)
    {
        String artist = Ranking.artistKey(work.artistDisplayName());
        if (artist != null) {
            for (int i = Math.max(0, placed.size() - ARTIST_GAP); i < placed.size(); i++) {
                if (artist.equals(Ranking.artistKey(placed.get(i).artistDisplayName()))) {
                    return false;
                }
            }
        }

        if (placed.size() >= MAX_RUN) {
            String group = groupOf(work);
            for (int i = placed.size() - MAX_RUN; i < placed.size(); i++) {
                if (!group.equals(groupOf(placed.get(i)))) {
                    return true;
                }
            }
            return false; // the last MAX_RUN are all this group
        }
        return true;
    }

    // Section id when the department belongs to a section, otherwise the department name.
    static String groupOf(RankedWork work)
    {
        for (Section section : Section.values()) {
            for (Museum museum : Museum.values()) {
                if (museum.getSource().equals(work.source())
                        && section.departments(museum).stream()
                                .anyMatch(d -> d.getCsvName().equals(work.department()))) {
                    return section.getId();
                }
            }
        }
        return work.department();
    }
}
