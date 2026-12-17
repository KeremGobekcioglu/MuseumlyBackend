package com.kg.museumly.backend.imagesize;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MetImageSizePicker {
    public record Candidate(long id, String sourceId, String url) {}

    private static final String BASE = """
            SELECT a.id, a.source_id, a.image_small_url
            FROM artworks a
            WHERE a.source = 'met'
              AND a.status = 'ACCEPTED'
              AND a.image_width IS NULL
              AND a.image_small_url ~ '[^[:space:]]'
              AND a.id > ?
            """;
    private static final String PILOT = """
              AND EXISTS (
                  SELECT 1 FROM placements p
                  WHERE p.artwork_id = a.id
                    AND p.position <= ?
                    AND p.list_key NOT LIKE '%@%'
              )
            """;
    private static final String ORDER = "ORDER BY a.id LIMIT ?";
    private static final RowMapper<Candidate> MAPPER = (rs, row) ->
            new Candidate(rs.getLong("id"), rs.getString("source_id"), rs.getString("image_small_url"));

    private final JdbcTemplate jdbc;

    public MetImageSizePicker(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Candidate> pickNext(long lastId, String scope, int pilotMaxPosition, int batchSize) {
        return switch (scope) {
            case "pilot" -> jdbc.query(BASE + PILOT + ORDER, MAPPER, lastId, pilotMaxPosition, batchSize);
            case "all" -> jdbc.query(BASE + ORDER, MAPPER, lastId, batchSize);
            default -> throw new IllegalArgumentException("Unknown image size scope: " + scope);
        };
    }
}
