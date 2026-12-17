package com.kg.museumly.backend;

import com.kg.museumly.backend.imagesize.MetImageSizePicker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class MetImageSizePickerTest {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MetImageSizePicker picker;

    @Test
    void allFiltersIneligibleRowsAndPagesWithoutPlacements() {
        long cursor = insert("met", "ACCEPTED", "previous");
        insert("cleveland", "ACCEPTED", "small");
        insert("met", "DISCOVERED", "small");
        insert("met", "ACCEPTED", " \t ");
        insert("met", "ACCEPTED", null);
        long measured = insert("met", "ACCEPTED", "small");
        jdbc.update("UPDATE artworks SET image_width = 10, image_height = 20 WHERE id = ?", measured);
        long next = insert("met", "ACCEPTED", "next");
        insert("met", "ACCEPTED", "later");

        assertThat(picker.pickNext(cursor, "all", 40, 1))
                .extracting(MetImageSizePicker.Candidate::id).containsExactly(next);
    }

    @Test
    void pilotIncludesOnlyEarlyNonEraPlacementsOnce() {
        long both = insert("met", "ACCEPTED", "both");
        long featured = insert("met", "ACCEPTED", "featured");
        long late = insert("met", "ACCEPTED", "late");
        long era = insert("met", "ACCEPTED", "era");
        insert("met", "ACCEPTED", "absent");
        jdbc.update("""
                INSERT INTO placements (list_key, position, artwork_id) VALUES
                ('section', 2, ?), ('featured', 1, ?), ('featured', 3, ?),
                ('section', 4, ?), ('section@era', 1, ?)
                """, both, both, featured, late, era);

        assertThat(picker.pickNext(0, "pilot", 3, 20))
                .extracting(MetImageSizePicker.Candidate::id).containsExactly(both, featured);
    }

    private long insert(String source, String status, String url) {
        return jdbc.queryForObject("""
                INSERT INTO artworks (source, source_id, department, status, image_small_url)
                VALUES (?, ?, 'Art', ?, ?) RETURNING id
                """, Long.class, source, UUID.randomUUID().toString(), status, url);
    }
}
