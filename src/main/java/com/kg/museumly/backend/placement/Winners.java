package com.kg.museumly.backend.placement;

import java.util.*;

public class Winners {

    private Winners(){}

    public static Comparator<RankedWork> BEST_FIRST = Comparator
            //met first
            .comparingInt((RankedWork w) -> w.source().equals("met") ? 0 : 1)
            .thenComparingInt(w -> w.accessionNumber() == null ? Integer.MAX_VALUE : w.accessionNumber().length())
            // source_id is text; as text "100" would sort before "99"
            .thenComparingLong(w -> Long.parseLong(w.sourceId()));

    public static Set<Long> pick(List<RankedWork> famousRows)
    {
        Map<String, RankedWork> best = new HashMap<>();
        for(RankedWork work : famousRows)
        {
            RankedWork current = best.get(work.wikidataId());
            if(current == null || BEST_FIRST.compare(work, current) < 0)
            {
                best.put(work.wikidataId(), work);
            }
        }
        Set<Long> ids = new HashSet<>();
        for (RankedWork winner : best.values()) {
            ids.add(winner.id());
        }
        return ids;
    }
}
