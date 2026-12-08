package com.kg.museumly.backend.fame;

import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class FameWriter {
    // Only touches rows that still have a value, so a re-run writes little.
    private static final String CLEAR_SQL = """
            UPDATE ARTWORKS
            SET wikidata_id = NULL, sitelinks = NULL
            WHERE source = ?
                AND (wikidata_id IS NOT NULL OR sitelinks IS NOT NULL)
            """;

    private static final String SET_MET_SQL = """
            UPDATE ARTWORKS
            SET wikidata_id = ?, sitelinks = ?
            WHERE source = 'met' AND source_id = ?
            """;

    private static final String SET_CLEVELAND_SQL = """
            UPDATE ARTWORKS
            SET wikidata_id = ?, sitelinks = ?
            WHERE source = 'cleveland' AND accession_number = ?
            """;
    private final JdbcTemplate jdbcTemplate;

    public FameWriter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Clear, then fill, in one transaction: if the fill fails, the clear is
    // rolled back too. Returns how many rows got a value.
    @Transactional
    public int replaceMet(Map<String, FameEntry> entries)
    {
        jdbcTemplate.update(CLEAR_SQL,"met");
        return setAll(SET_MET_SQL, entries);
    }

    @Transactional
    public int replaceCleveland(Map<String, FameEntry> entries) {
        jdbcTemplate.update(CLEAR_SQL, "cleveland");
        return setAll(SET_CLEVELAND_SQL, entries);
    }

    private int setAll(String sql, Map<String, FameEntry> entries)
    {
        List<Map.Entry<String,FameEntry>> rows = new ArrayList<>(entries.entrySet());
        int[][] results = jdbcTemplate.batchUpdate(sql, rows , 1000,
                ( PreparedStatement ps, Map.Entry<String, FameEntry> row) ->
                {
                    ps.setString(1, row.getValue().qid());
                    ps.setInt(2, row.getValue().sitelinks());
                    ps.setString(3, row.getKey());
                }

        );
        int updated = 0;
        for (int[] batch : results) {
            for (int count : batch) {
                updated += count;
            }
        }
        return updated;
    }
}
