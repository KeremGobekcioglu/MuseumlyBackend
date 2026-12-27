package com.kg.museumly.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Tests: Flyway migrations applied on real Postgres and the DB-level constraints on artworks/users.
// Extend: new migrations need no test change; for a new constraint add one insert + assertThatThrownBy.
// A failing statement poisons the Postgres transaction, so keep it as the LAST statement of its test.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaConstraintsIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Every .sql file in db/migration must be applied; a misnamed file (e.g. V8_foo.sql) is silently skipped by Flyway.
    @Test
    void allFlywayMigrationsAppliedSuccessfully() throws IOException {
        int filesOnClasspath = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:db/migration/*.sql").length;
        Integer applied = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class);

        assertThat(filesOnClasspath).isPositive();
        assertThat(applied).isEqualTo(filesOnClasspath);
    }

    @Test
    void artworks_rejectsUnknownStatus() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO artworks (source, source_id, department, status) VALUES ('met', 's1', 'Asian Art', 'BOGUS')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void artworks_sourceAndSourceIdMustBeUnique_butSameIdInAnotherSourceIsFine() {
        jdbcTemplate.update("INSERT INTO artworks (source, source_id, department) VALUES ('met', 'dup', 'Asian Art')");
        jdbcTemplate.update("INSERT INTO artworks (source, source_id, department) VALUES ('cleveland', 'dup', 'Asian Art')");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO artworks (source, source_id, department) VALUES ('met', 'dup', 'Asian Art')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void artworks_newRowDefaultsToDiscoveredWithZeroAttempts() {
        Long id = jdbcTemplate.queryForObject(
                "INSERT INTO artworks (source, source_id, department) VALUES ('met', 'defaults', 'Asian Art') RETURNING id",
                Long.class);

        var row = jdbcTemplate.queryForMap("SELECT status, attempts FROM artworks WHERE id = ?", id);

        assertThat(row.get("status")).isEqualTo("DISCOVERED");
        assertThat(row.get("attempts")).isEqualTo(0);
    }

    @Test
    void users_googleSubMustBeUnique() {
        jdbcTemplate.update("INSERT INTO users (google_sub, email, member_number) VALUES ('sub-x', 'a@example.com', 1)");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO users (google_sub, email, member_number) VALUES ('sub-x', 'b@example.com', 2)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // Account deletion is one DELETE on users, so every table with user data must cascade from it.
    @Test
    void everyForeignKeyToUsers_cascadesOnDelete() {
        List<Map<String, Object>> keys = jdbcTemplate.queryForList("""
                SELECT conrelid::regclass::text AS table_name, conname::text AS name, confdeltype::text AS on_delete
                FROM pg_constraint
                WHERE contype = 'f' AND confrelid = 'users'::regclass
                """);

        assertThat(keys).extracting(key -> key.get("table_name"))
                .contains("favorites", "shares", "refresh_tokens");
        assertThat(keys).allSatisfy(key -> assertThat(key.get("on_delete")).isEqualTo("c")); // c = CASCADE
    }

    @Test
    void everyUserIdColumn_hasAForeignKeyToUsers() {
        List<String> withoutKey = jdbcTemplate.queryForList("""
                SELECT c.oid::regclass::text
                FROM pg_attribute a
                JOIN pg_class c ON c.oid = a.attrelid
                JOIN pg_namespace n ON n.oid = c.relnamespace
                WHERE a.attname = 'user_id' AND NOT a.attisdropped
                  AND c.relkind IN ('r', 'p')
                  AND n.nspname NOT IN ('pg_catalog', 'information_schema')
                  AND NOT EXISTS (
                      SELECT 1 FROM pg_constraint k
                      WHERE k.contype = 'f' AND k.conrelid = c.oid
                        AND k.confrelid = 'users'::regclass AND k.conkey = ARRAY[a.attnum])
                """, String.class);

        assertThat(withoutKey).isEmpty();
    }
}
