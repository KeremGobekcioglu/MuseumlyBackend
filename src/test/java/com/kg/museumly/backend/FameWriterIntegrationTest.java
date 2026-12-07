package com.kg.museumly.backend;

import com.kg.museumly.backend.fame.FameEntry;
import com.kg.museumly.backend.fame.FameWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Tests: FameWriter replaces one museum's fame values (clear, then fill) on real Postgres.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class FameWriterIntegrationTest {

    @Autowired
    private FameWriter fameWriter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void replaceMet_updatesListedRow_clearsOtherMetRows_leavesClevelandAlone() {
        insert("met", "fame-listed", "Q1", 10);
        insert("met", "fame-dropped", "Q2", 20);
        insert("cleveland", "fame-cleveland", "Q3", 30);

        int updated = fameWriter.replaceMet(Map.of("fame-listed", new FameEntry("Q100", 99)));

        assertThat(updated).isEqualTo(1);
        assertFame("met", "fame-listed", "Q100", 99);
        assertFame("met", "fame-dropped", null, null);
        assertFame("cleveland", "fame-cleveland", "Q3", 30);
    }

    // Cleveland matches on accession_number, not source_id.
    @Test
    void replaceCleveland_matchesAccessionNumber_andLeavesMetAlone() {
        insert("cleveland", "fame-cle-listed", "Q1", 10);
        insert("cleveland", "fame-cle-dropped", "Q2", 20);
        insert("met", "fame-met", "Q3", 30);
        jdbcTemplate.update("UPDATE artworks SET accession_number = '1916.1' WHERE source_id IN ('fame-cle-listed', 'fame-met')");

        int updated = fameWriter.replaceCleveland(Map.of("1916.1", new FameEntry("Q100", 99)));

        assertThat(updated).isEqualTo(1);
        assertFame("cleveland", "fame-cle-listed", "Q100", 99);
        assertFame("cleveland", "fame-cle-dropped", null, null);
        assertFame("met", "fame-met", "Q3", 30);
    }

    private void insert(String source, String sourceId, String qid, int sitelinks) {
        jdbcTemplate.update(
                "INSERT INTO artworks (source, source_id, department, wikidata_id, sitelinks) VALUES (?, ?, 'Asian Art', ?, ?)",
                source, sourceId, qid, sitelinks);
    }

    private void assertFame(String source, String sourceId, String qid, Integer sitelinks) {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT wikidata_id, sitelinks FROM artworks WHERE source = ? AND source_id = ?", source, sourceId);
        assertThat(row.get("wikidata_id")).isEqualTo(qid);
        assertThat(row.get("sitelinks")).isEqualTo(sitelinks);
    }
}
