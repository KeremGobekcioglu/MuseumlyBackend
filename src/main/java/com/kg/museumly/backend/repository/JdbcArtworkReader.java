package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.dtos.artwork.ListEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

// Serving reads. One column list and one mapper, so every endpoint returns the same artwork shape.
@Component
public class JdbcArtworkReader implements ArtworkReader{
    private static final String UNTITLED = "Untitled";

    private static final String COLUMNS = """
            a.source, a.source_id, a.title, a.object_name,
            a.artist_display_name, a.artist_display_bio, a.object_date, a.begin_year,
            a.classification, a.department, a.medium, a.dimensions, a.credit_line,
            a.culture, a.period, a.image_small_url, a.image_url,
            a.image_width, a.image_height, a.description, a.did_you_know
            """;
    private static final String FROM_LIST = """
            FROM placements p
            JOIN artworks a ON a.id = p.artwork_id
            """;

    private static final String AFTER_SQL = "SELECT p.position, " + COLUMNS + FROM_LIST + """
            WHERE p.list_key = ? AND p.position > ? AND a.status = 'ACCEPTED'
            ORDER BY p.position
            LIMIT ?
            """;

    // Nearest rows first; the caller reverses them back into list order.
    private static final String BEFORE_SQL = "SELECT p.position, " + COLUMNS + FROM_LIST + """
            WHERE p.list_key = ? AND p.position < ? AND a.status = 'ACCEPTED'
            ORDER BY p.position DESC
            LIMIT ?
            """;

    private static final String ONE_SQL = "SELECT " + COLUMNS + """
            FROM artworks a
            WHERE a.source = ? AND a.source_id = ? AND a.status = 'ACCEPTED'
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcArtworkReader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ListEntry> readAfter(String listKey, int after, int limit)
    {
        return jdbcTemplate.query(AFTER_SQL, this::mapEntry, listKey, after, limit);
    }
    @Override
    public List<ListEntry> readBefore(String listKey, int before, int limit) {
        return jdbcTemplate.query(BEFORE_SQL, this::mapEntry, listKey, before, limit);
    }

    // query, not queryForObject: that one throws when there is no row, and the catch-all would make it a 500.
    @Override
    public Optional<ArtworkItem> find(String source, String sourceId) {
        List<ArtworkItem> rows = jdbcTemplate.query(ONE_SQL, (rs, rowNum) -> mapItem(rs), source, sourceId);
        if(rows.isEmpty())
        {
            return Optional.empty();
        }
        return Optional.of(rows.getFirst());
    }

    private ListEntry mapEntry(ResultSet rs, int rowNum) throws SQLException
    {
        return new ListEntry(rs.getInt("position"), mapItem(rs));
    }
    private ArtworkItem mapItem(ResultSet rs) throws SQLException {
        return new ArtworkItem(
                rs.getString("source"),
                rs.getString("source_id"),
                displayTitle(rs.getString("title"), rs.getString("object_name")),
                firstPart(rs.getString("artist_display_name")),
                firstPart(rs.getString("artist_display_bio")),
                rs.getString("object_date"),
                rs.getObject("begin_year", Integer.class),
                rs.getString("classification"),
                rs.getString("department"),
                rs.getString("medium"),
                rs.getString("dimensions"),
                rs.getString("credit_line"),
                rs.getString("culture"),
                rs.getString("period"),
                rs.getString("image_small_url"),
                rs.getString("image_url"),
                rs.getObject("image_width", Integer.class),
                rs.getObject("image_height", Integer.class),
                rs.getString("description"),
                rs.getString("did_you_know"));
    }

    static String displayTitle(String title, String objectName) {
        if (title != null && !title.isBlank()) {
            return title;
        }
        if (objectName != null && !objectName.isBlank()) {
            return objectName;
        }
        return UNTITLED;
    }

    // The Met CSV joins several constituents with '|'; clients get the first.
    // indexOf, not split("|"): split takes a regex, where '|' means "or".
    static String firstPart(String raw) {
        if (raw == null) {
            return null;
        }
        int bar = raw.indexOf('|');
        String first = (bar < 0 ? raw : raw.substring(0, bar)).trim();
        return first.isEmpty() ? null : first;
    }
}
