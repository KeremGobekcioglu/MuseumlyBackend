-- Ranking signals (cleveland-move-decisions §6) and fame columns
-- (featured-and-fame-decisions §10). All nullable: NULL means the museum
-- doesn't have this signal, or it hasn't been filled yet.
ALTER TABLE artworks
    ADD COLUMN gallery          TEXT,
    ADD COLUMN is_highlight     BOOLEAN,
    ADD COLUMN is_timeline_work BOOLEAN,
    ADD COLUMN exhibition_count INTEGER,
    ADD COLUMN accession_number TEXT,
    ADD COLUMN wikidata_id      TEXT,
    ADD COLUMN sitelinks        INTEGER;