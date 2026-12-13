package com.kg.museumly.backend.placement;

import com.kg.museumly.backend.fame.FameFile;
import com.kg.museumly.backend.section.Department;
import com.kg.museumly.backend.section.Era;
import com.kg.museumly.backend.section.Museum;
import com.kg.museumly.backend.section.Section;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class PileReader {
    // The columns RankedWork needs. Signals a museum lacks become false / 0 here, never null.
    // No WHERE: each read adds its own.
    private static final String SELECT_SQL = """
            SELECT id, source, source_id, department, classification, artist_display_name, gallery,
                COALESCE(is_highlight, false) AS highlight,
                COALESCE(is_timeline_work, false) AS timeline_work,
                (did_you_know IS NOT NULL AND did_you_know <> '') AS has_did_you_know,
                COALESCE(exhibition_count, 0)     AS exhibition_count,
                accession_number, wikidata_id, sitelinks
            FROM artworks
            """;
    private static final String FAMOUS_SQL = SELECT_SQL + """
            WHERE status = 'ACCEPTED' AND sitelinks >= ?
            """;
    private final JdbcTemplate jdbcTemplate;

    public PileReader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    private RankedWork mapRow(ResultSet rs, int rowNum) throws SQLException
    {
        return new RankedWork(
                rs.getLong("id"),
                rs.getString("source"),
                rs.getString("source_id"),
                rs.getString("department"),
                rs.getString("classification"),
                rs.getString("artist_display_name"),
                rs.getString("gallery"),
                rs.getBoolean("highlight"),
                rs.getBoolean("timeline_work"),
                rs.getBoolean("has_did_you_know"),
                rs.getInt("exhibition_count"),
                rs.getString("accession_number"),
                rs.getString("wikidata_id"),
                rs.getObject("sitelinks", Integer.class));
    }
    public List<RankedWork> readFamous()
    {
        return jdbcTemplate.query(FAMOUS_SQL , this::mapRow, FameFile.MIN_SITELINKS);
    }
    // eraCondition is "" for a whole section, or " AND era_year BETWEEN ? AND ?" with its two years in eraArgs.
    private List<RankedWork> read(Section section, String eraCondition, List<Object> eraArgs)
    {
        // One "source = ? AND department IN (...)" per museum that has something listed.
        List<String> museums = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (Museum museum : Museum.values()) {
            List<Department> departments = section.listedDepartments(museum);
            if (departments.isEmpty()) {
                continue;
            }
            String marks = String.join(", ", Collections.nCopies(departments.size(), "?"));
            museums.add("(source = ? AND department IN (" + marks + "))");
            args.add(museum.getSource());
            for (Department department : departments) {
                args.add(department.getCsvName());
            }
        }
        if (museums.isEmpty()) {
            return List.of();
        }
        String sql = SELECT_SQL
                + "WHERE status = 'ACCEPTED'\n"
                + "  AND (" + String.join(" OR ", museums) + ")\n"
                + eraCondition;
        args.addAll(eraArgs);
        return jdbcTemplate.query(sql, this::mapRow, args.toArray());
    }
    public List<RankedWork> readSection(Section section)
    {
        return read(section, "", List.of());
    }

    public List<RankedWork> readSectionEra(Section section, Era era)
    {
        return read(section, "  AND era_year BETWEEN ? AND ?\n", List.of(era.getBegin(), era.getEnd()));
    }
}
