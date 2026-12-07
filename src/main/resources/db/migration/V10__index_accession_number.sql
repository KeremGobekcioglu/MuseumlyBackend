-- The fame importer finds Cleveland rows by accession number
-- (featured-and-fame-decisions §4). Not unique: Met Object Numbers repeat.
CREATE INDEX idx_artworks_source_accession ON artworks (source, accession_number);