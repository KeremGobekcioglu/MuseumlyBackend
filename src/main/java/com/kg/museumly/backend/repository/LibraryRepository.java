package com.kg.museumly.backend.repository;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Favorites and shares SQL. Two tables, so every statement names its table: no shared WHERE kind = ?.
@Repository
public class LibraryRepository {

    public record ArtworkRef(long id, boolean accepted) {}
    public record LibraryRow(ArtworkItem artwork, Instant at) {}

    private static final String VERSION_SQL = "SELECT library_version FROM users WHERE id = ?";

    // UPDATE locks the user's row until commit, so two batches for one user run one after the other.
    private static final String BUMP_SQL = """
            UPDATE users SET library_version = library_version + 1
            WHERE id = ?
            RETURNING library_version
            """;

    private static final String FIND_ARTWORK_SQL = """
            SELECT id, status = 'ACCEPTED' AS accepted
            FROM artworks
            WHERE source = ? AND source_id = ?
            """;

    // ACCEPTED only, like the lists. a.id DESC breaks ties so the order is always the same.
    private static final String FAVORITES_SQL = "SELECT " + JdbcArtworkReader.COLUMNS + """
            , f.favorited_at AS at
            FROM favorites f
            JOIN artworks a ON a.id = f.artwork_id
            WHERE f.user_id = ? AND a.status = 'ACCEPTED'
            ORDER BY f.favorited_at DESC, a.id DESC
            """;

    private static final String SHARES_SQL = "SELECT " + JdbcArtworkReader.COLUMNS + """
            , s.shared_at AS at
            FROM shares s
            JOIN artworks a ON a.id = s.artwork_id
            WHERE s.user_id = ? AND a.status = 'ACCEPTED'
            ORDER BY s.shared_at DESC, a.id DESC
            """;

    // clock_timestamp(), not now(): now() is the transaction's start time, so a whole batch would share one time.
    // ON CONFLICT ... DO UPDATE: adding again moves the time forward (the latest add counts).
    private static final String ADD_FAVORITE_SQL = """
            INSERT INTO favorites (user_id, artwork_id, favorited_at)
            VALUES (?, ?, clock_timestamp())
            ON CONFLICT (user_id, artwork_id) DO UPDATE SET favorited_at = EXCLUDED.favorited_at
            """;

    private static final String REMOVE_FAVORITE_SQL = "DELETE FROM favorites WHERE user_id = ? AND artwork_id = ?";

    private static final String ADD_SHARE_SQL = """
            INSERT INTO shares (user_id, artwork_id, shared_at)
            VALUES (?, ?, clock_timestamp())
            ON CONFLICT (user_id, artwork_id) DO UPDATE SET shared_at = EXCLUDED.shared_at
            """;

    private final JdbcTemplate jdbcTemplate;

    public LibraryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Empty = no such user.
    public Optional<Long> version(UUID userId) {
        return first(jdbcTemplate.query(VERSION_SQL, (rs, n) -> rs.getLong(1), userId));
    }

    // Empty = no such user.
    public Optional<Long> bumpVersion(UUID userId) {
        return first(jdbcTemplate.query(BUMP_SQL, (rs, n) -> rs.getLong(1), userId));
    }

    // Any status: removing needs the id even if the work was rejected later.
    public Optional<ArtworkRef> findArtwork(String source, String sourceId) {
        return first(jdbcTemplate.query(FIND_ARTWORK_SQL,
                (rs, n) -> new ArtworkRef(rs.getLong("id"), rs.getBoolean("accepted")), source, sourceId));
    }

    public List<LibraryRow> favorites(UUID userId) {
        return jdbcTemplate.query(FAVORITES_SQL, (rs, n) -> new LibraryRow(
                JdbcArtworkReader.mapItem(rs), rs.getObject("at", OffsetDateTime.class).toInstant()), userId);
    }

    public List<LibraryRow> shares(UUID userId) {
        return jdbcTemplate.query(SHARES_SQL, (rs, n) -> new LibraryRow(
                JdbcArtworkReader.mapItem(rs), rs.getObject("at", OffsetDateTime.class).toInstant()), userId);
    }

    public void addFavorite(UUID userId, long artworkId) {
        jdbcTemplate.update(ADD_FAVORITE_SQL, userId, artworkId);
    }

    public void removeFavorite(UUID userId, long artworkId) {
        jdbcTemplate.update(REMOVE_FAVORITE_SQL, userId, artworkId);
    }

    public void addShare(UUID userId, long artworkId) {
        jdbcTemplate.update(ADD_SHARE_SQL, userId, artworkId);
    }

    private static <T> Optional<T> first(List<T> rows) {
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }
}
