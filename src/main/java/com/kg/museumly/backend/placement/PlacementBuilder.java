package com.kg.museumly.backend.placement;
import com.kg.museumly.backend.section.Department;
import com.kg.museumly.backend.section.Era;
import com.kg.museumly.backend.section.Museum;
import com.kg.museumly.backend.section.Section;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

@Component
public class PlacementBuilder {

    private static final Logger log = LoggerFactory.getLogger(PlacementBuilder.class);


    static final long SEED = 20261210L;
    static final int BLOCK_SIZE = 20;    // works per museum turn
    private static final String INSERT_SQL =
            "INSERT INTO placements (list_key, position, artwork_id) VALUES (?, ?, ?)";
    private final PileReader reader;
    private final JdbcTemplate jdbcTemplate;

    public PlacementBuilder(PileReader reader, JdbcTemplate jdbcTemplate)
    {
        this.reader = reader;
        this.jdbcTemplate = jdbcTemplate;
    }

    // Wipes placements and rebuilds all lists. One transaction: if anything fails, the old lists stay.
    @Transactional
    public void build()
    {
        long start = System.currentTimeMillis();
        jdbcTemplate.update("DELETE FROM placements");
        List<RankedWork> famous = reader.readFamous();
        Set<Long> winners = Winners.pick(famous);

        int lists = 0, rows = 0;
        for(Section section : Section.values())
        {
            rows += buildSectionList(ListKeys.section(section), section, reader.readSection(section), winners);
            lists++;
            for( Era era : section.eras())
            {
                String listKey = ListKeys.sectionEra(section, era);
                rows += buildSectionList(listKey, section, reader.readSectionEra(section, era), winners);
                lists++;
            }
        }
        List<Long> featured = featuredOrder(famous, winners);
        write(ListKeys.FEATURED, featured);
        lists++;
        rows += featured.size();

        log.info("Placements built: {} lists, {} rows, {} famous winners, {} ms",
                lists, rows, winners.size(), System.currentTimeMillis() - start);
    }
    // Pure: the featured list as artwork ids. Only winner rows; FeaturedOrder decides the order.
    static List<Long> featuredOrder(List<RankedWork> famous, Set<Long> winners)
    {
        List<RankedWork> featuredRows = new ArrayList<>();
        for (RankedWork row : famous) {
            if (winners.contains(row.id())) {
                featuredRows.add(row);
            }
        }
        List<Long> ids = new ArrayList<>();
        for (RankedWork row : FeaturedOrder.order(featuredRows)) {
            ids.add(row.id());
        }
        return ids;
    }
    // Pure: one section (or section@era) list as artwork ids, in order. No database.
    static List<Long> sectionOrder(Section section, List<RankedWork> rows, Set<Long> winners)
    {
        List<Deque<Long>> clevelandPiles = piles(section, Museum.CLEVELAND, rows, winners);
        List<Deque<Long>> metPiles = piles(section, Museum.MET, rows, winners);
        return MuseumTurns.deal(List.of(clevelandPiles, metPiles), BLOCK_SIZE);
    }

    private static List<Deque<Long>> piles(Section section, Museum museum, List<RankedWork> rows, Set<Long> winners)
    {
        List<Deque<Long>> piles = new ArrayList<>();
        for (Department department : section.listedDepartments(museum)) {
            piles.add(pile(rows, museum.getSource(), department.getCsvName(), winners));
        }
        return piles;
    }

    private int buildSectionList(String listKey, Section section, List<RankedWork> rows, Set<Long> winners)
    {
        List<Long> order = sectionOrder(section, rows, winners);
        write(listKey, order);
        return order.size();
    }

    // The rows of one department, sorted, as a queue of artwork ids.
    private static Deque<Long> pile(List<RankedWork> rows, String source, String department, Set<Long> winners)
    {
        List<RankedWork> pile = new ArrayList<>();
        for (RankedWork row : rows) {
            if (row.source().equals(source) && row.department().equals(department)) {
                pile.add(row);
            }
        }
        Deque<Long> ids = new ArrayDeque<>();
        for (RankedWork row : Ranking.sortPile(pile, winners, SEED)) {
            ids.add(row.id());
        }
        return ids;
    }

    // Position = index + 1. One batch per list.
    private void write(String listKey, List<Long> artworkIds)
    {
        List<Object[]> batch = new ArrayList<>(artworkIds.size());
        for (int i = 0; i < artworkIds.size(); i++) {
            batch.add(new Object[] {listKey, i + 1, artworkIds.get(i)});
        }
        jdbcTemplate.batchUpdate(INSERT_SQL, batch);
    }
}
