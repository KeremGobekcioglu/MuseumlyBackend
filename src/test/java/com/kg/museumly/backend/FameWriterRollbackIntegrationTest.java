package com.kg.museumly.backend;

import com.kg.museumly.backend.fame.FameEntry;
import com.kg.museumly.backend.fame.FameWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Not @Transactional on purpose: a test transaction would hide whether FameWriter has its own.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FameWriterRollbackIntegrationTest {

    @Autowired
    private FameWriter fameWriter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void deleteRow() {
        jdbcTemplate.update("DELETE FROM artworks WHERE source = 'met' AND source_id = 'fame-rollback'");
    }

    @Test
    void failedFillAlsoRollsBackTheClear() {
        jdbcTemplate.update("INSERT INTO artworks (source, source_id, department, wikidata_id, sitelinks) "
                + "VALUES ('met', 'fame-rollback', 'Asian Art', 'Q1', 10)");

        // Postgres rejects a NUL character in TEXT, so the fill fails after the clear has run.
        assertThatThrownBy(() -> fameWriter.replaceMet(Map.of("fame-rollback", new FameEntry("Q\0", 1))))
                .isInstanceOf(DataAccessException.class);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT wikidata_id, sitelinks FROM artworks WHERE source = 'met' AND source_id = 'fame-rollback'");
        assertThat(row.get("wikidata_id")).isEqualTo("Q1");
        assertThat(row.get("sitelinks")).isEqualTo(10);
    }
}
