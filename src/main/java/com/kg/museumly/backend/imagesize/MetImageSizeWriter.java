package com.kg.museumly.backend.imagesize;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class MetImageSizeWriter {
    private final JdbcTemplate jdbc;

    public MetImageSizeWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(long id, int width, int height) {
        jdbc.update("""
                UPDATE artworks SET image_width = ?, image_height = ?, updated_at = now()
                WHERE id = ? AND image_width IS NULL
                """, width, height, id);
    }
}
