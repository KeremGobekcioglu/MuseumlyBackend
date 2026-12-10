# Placements builder: recon findings

Paths are relative to the repo root.

## 1. Fame threshold
- **Constant:** `src/main/java/com/kg/museumly/backend/fame/FameFile.java:20`
  - `public static final int MIN_SITELINKS = 3;`
  - It lives in `public final class FameFile` (line 15), which has a private constructor.
- **Decider:** `FameFile.java:57`, `public static boolean isFamous(FameEntry entry)`.
  - It returns false for a null entry, otherwise `entry.sitelinks() >= MIN_SITELINKS` (lines 58-61).
  - `FameEntry` is `record FameEntry(String qid, int sitelinks)` (`fame/FameEntry.java:4`).
- **Production callers:**
  - `parser/MetCsvImportRunner.java:89`: `FameFile.isFamous(fame.get(objectId))`
  - `parser/ClevelandJsonMapper.java:113`: inside the private helper `isFamous(String accession, Map<String,FameEntry>)`, which is called at line 35.
- **Test callers:** `src/test/.../fame/FameFileTest.java:54-56`.
- **Not tied to the constant:** `placement/Ranking.java:83` only mentions "sitelinks >= 3" in a comment. `sortPile` takes a `Set<Long> famous` of ids, so it doesn't call `isFamous` or use `MIN_SITELINKS`.

## 2. `artworks` columns
All are in `V3__create_artworks_table.sql` unless noted. The table is created there; V1 and V2 don't touch it (V1 is just a comment, V2 is the users table).

| Column | SQL type | Migration |
|---|---|---|
| id | `BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY` | V3:2 |
| source | `TEXT NOT NULL` | V3:5 |
| source_id | `TEXT NOT NULL` | V3:6 |
| department | `TEXT NOT NULL` | V3:9 |
| classification | `TEXT` | V3:17 |
| artist_display_name | `TEXT` | V3:12 |
| begin_year | `INTEGER` | V3:15 |
| end_year | `INTEGER` | V3:16 |
| status | `TEXT NOT NULL DEFAULT 'DISCOVERED'`, CHECK limits it to DISCOVERED, ACCEPTED, REJECTED, FAILED | V3:25, V3:36-37 |
| did_you_know | `TEXT` | V8:3 |
| gallery | `TEXT` | V9:5 |
| is_highlight | `BOOLEAN` | V9:6 |
| is_timeline_work | `BOOLEAN` | V9:7 |
| exhibition_count | `INTEGER` | V9:8 |
| accession_number | `TEXT` | V9:9 |
| wikidata_id | `TEXT` | V9:10 |
| sitelinks | `INTEGER` | V9:11 |

- The V9 columns are all nullable.
- **`era_year` exists.** Added in `V5__add_era_year.sql:2-3` as `era_year integer GENERATED ALWAYS AS (floor((begin_year + end_year) / 2.0)::integer) STORED`. It is NULL whenever either year is NULL.
- Other constraints:
  - `UNIQUE (source, source_id)` is `uq_artworks_source` (V3:35).
  - V10 adds the index `idx_artworks_source_accession` on `(source, accession_number)`.
  - V11 creates `placements(list_key TEXT, position INTEGER, artwork_id BIGINT REFERENCES artworks(id))`. Its primary key is `(list_key, position)` and it has `UNIQUE (list_key, artwork_id)`.

## 3. How existing code reads the database
- **`MetCandidatePicker`** (`crawler/MetCandidatePicker.java`):
  - `@Component` (line 10), plain `JdbcTemplate`, constructor injection (lines 30-34).
  - SQL is a text-block constant `PICK_SQL` (lines 14-29) with a positional `?`.
  - Query at line 39: `jdbcTemplate.query(PICK_SQL, this::mapRow, targetPerDepartment)`.
  - Rows are mapped by a private method reference `mapRow(ResultSet rs, int rowNum)` (lines 42-48). It reads with `rs.getLong("id")` and `rs.getString(...)`, then builds the record `new MetCandidate(id, sourceId, department)`.
- **`MetEnrichmentWriter`** (`crawler/MetEnrichmentWriter.java:7-13`): `@Component`, plain `JdbcTemplate`, constructor injection, `jdbcTemplate.update(...)`.
- **`MetArtworkService`** uses a different style:
  - `@Service` (`service/MetArtworkService.java:16`), takes an `ArtworkRepository` (line 18).
  - `ArtworkRepository` (`repository/ArtworkRepository.java:13`) is a Spring Data JPA `Repository<Artwork, Long>` with `@Query` at lines 22 and 43.
  - The service method is `@Transactional(readOnly = true)`.
- `NamedParameterJdbcTemplate` is not used anywhere in `src/main`.

## 4. Tests
- Both assertion libraries are used.
- **AssertJ** is more common, with 11 static imports of `org.assertj.core.api.Assertions.assertThat`. Example: `src/test/.../MetCandidatePickerTest.java:15` (import), `assertThat(picked).hasSize(1)` at line 40.
- **JUnit `Assertions`** is also used, e.g. `fame/FameFileTest.java:54-56` (`assertFalse`, `assertTrue`).
- Not checked: which one the `placement` tests use.
