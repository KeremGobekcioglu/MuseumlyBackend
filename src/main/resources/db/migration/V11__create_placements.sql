CREATE TABLE placements (
    list_key TEXT NOT NULL,
    position INTEGER NOT NULL,
    artwork_id BIGINT NOT NULL REFERENCES artworks (id),
    PRIMARY KEY (list_key, position),
    UNIQUE (list_key, artwork_id)
);