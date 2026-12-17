package com.kg.museumly.backend;

import com.kg.museumly.backend.imagesize.MetImageSizeWriter;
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
class MetImageSizeWriterTest {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private MetImageSizeWriter writer;

    @Test
    void writesOnlyDimensionsAndTimestampOnce() {
        long id = jdbc.queryForObject("""
                INSERT INTO artworks (source, source_id, department, status, image_small_url, updated_at)
                VALUES ('met', ?, 'Art', 'ACCEPTED', 'small', now() - interval '1 day') RETURNING id
                """, Long.class, UUID.randomUUID().toString());
        var before = jdbc.queryForMap("SELECT * FROM artworks WHERE id = ?", id);

        writer.save(id, 800, 509);
        var after = jdbc.queryForMap("SELECT * FROM artworks WHERE id = ?", id);
        assertThat(after.get("updated_at")).isNotEqualTo(before.get("updated_at"));
        before.put("updated_at", after.get("updated_at"));
        before.put("image_width", 800);
        before.put("image_height", 509);
        assertThat(after).isEqualTo(before);

        writer.save(id, 10, 20);
        assertThat(jdbc.queryForMap("SELECT * FROM artworks WHERE id = ?", id)).isEqualTo(after);
    }
}
