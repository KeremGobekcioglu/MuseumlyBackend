package com.kg.museumly.backend.parser;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.util.List;

// Upserts Cleveland rows as ACCEPTED: the dump already has image URLs and sizes, so no worker.
// Never add wikidata_id / sitelinks to the SET list: the fame importer owns them.
@Component
public class ClevelandArtworkWriter {

    private static final String UPSERT_SQL = """
            INSERT INTO artworks (
                source, source_id, department, title,
                artist_display_name, artist_display_bio, object_date, period,
                begin_year, end_year, classification, medium, dimensions,
                credit_line, culture, image_small_url, image_url,
                image_width, image_height, description, did_you_know,
                accession_number, gallery, exhibition_count, status
            ) VALUES (
                'cleveland',
                ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?,
                ?, ?, ?,
                'ACCEPTED'
            )
            ON CONFLICT (source, source_id) DO UPDATE SET
                department          = EXCLUDED.department,
                title               = EXCLUDED.title,
                artist_display_name = EXCLUDED.artist_display_name,
                artist_display_bio  = EXCLUDED.artist_display_bio,
                object_date         = EXCLUDED.object_date,
                period              = EXCLUDED.period,
                begin_year          = EXCLUDED.begin_year,
                end_year            = EXCLUDED.end_year,
                classification      = EXCLUDED.classification,
                medium              = EXCLUDED.medium,
                dimensions          = EXCLUDED.dimensions,
                credit_line         = EXCLUDED.credit_line,
                culture             = EXCLUDED.culture,
                image_small_url     = EXCLUDED.image_small_url,
                image_url           = EXCLUDED.image_url,
                image_width         = EXCLUDED.image_width,
                image_height        = EXCLUDED.image_height,
                description         = EXCLUDED.description,
                did_you_know        = EXCLUDED.did_you_know,
                accession_number    = EXCLUDED.accession_number,
                gallery            = EXCLUDED.gallery,
                exhibition_count    = EXCLUDED.exhibition_count,
                status             = EXCLUDED.status,
                updated_at          = now()
            """;

    private final JdbcTemplate jdbcTemplate;

    public ClevelandArtworkWriter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void upsertBatch(List<ClevelandJsonRow> rows) {
        jdbcTemplate.batchUpdate(UPSERT_SQL, rows, rows.size(),
                (PreparedStatement ps, ClevelandJsonRow row) -> {
                    ps.setString(1, row.sourceId());
                    ps.setString(2, row.department());
                    ps.setString(3, row.title());
                    ps.setString(4, row.artistDisplayName());
                    ps.setString(5, row.artistDisplayBio());
                    ps.setString(6, row.objectDate());
                    ps.setString(7, row.period());
                    ps.setObject(8, row.beginYear(), Types.INTEGER);
                    ps.setObject(9, row.endYear(), Types.INTEGER);
                    ps.setString(10, row.classification());
                    ps.setString(11, row.medium());
                    ps.setString(12, row.dimensions());
                    ps.setString(13, row.creditLine());
                    ps.setString(14, row.culture());
                    ps.setString(15, row.imageSmallUrl());
                    ps.setString(16, row.imageUrl());
                    ps.setObject(17, row.imageWidth(), Types.INTEGER);
                    ps.setObject(18, row.imageHeight(), Types.INTEGER);
                    ps.setString(19, row.description());
                    ps.setString(20, row.didYouKnow());
                    ps.setString(21, row.accessionNumber());
                    ps.setString(22, row.gallery());
                    ps.setInt(23, row.exhibitionCount());
                });
    }
}