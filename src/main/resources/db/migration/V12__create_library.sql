-- Step 6: favorites and shares of signed-in users. Two tables on purpose, so their rules can drift apart.
-- library_version: +1 in the same transaction as every write; the app's ETag.
ALTER TABLE users ADD COLUMN library_version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE favorites (
                           user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                           artwork_id   BIGINT      NOT NULL REFERENCES artworks (id),
                           favorited_at TIMESTAMPTZ NOT NULL,
                           PRIMARY KEY (user_id, artwork_id)
);

CREATE TABLE shares (
                        user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                        artwork_id BIGINT      NOT NULL REFERENCES artworks (id),
                        shared_at  TIMESTAMPTZ NOT NULL,
                        PRIMARY KEY (user_id, artwork_id)
);