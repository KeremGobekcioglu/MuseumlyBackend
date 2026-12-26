-- 01 refresh tokens: one row per issued refresh token. Rows of one login share a session_id (a "family").
-- Only the SHA-256 hex of the token is stored; the raw value exists only in the app.
CREATE TABLE refresh_tokens (
                                id          UUID         PRIMARY KEY,
                                user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                                session_id  UUID         NOT NULL,
                                token_hash  VARCHAR(64)  NOT NULL UNIQUE,
                                created_at  TIMESTAMPTZ  NOT NULL,
                                expires_at  TIMESTAMPTZ  NOT NULL,
                                consumed_at TIMESTAMPTZ,
                                revoked_at  TIMESTAMPTZ
);

CREATE INDEX refresh_tokens_user_id_idx ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_session_id_idx ON refresh_tokens (session_id);

-- At most one live token per session. Spent rows stay for replay detection and are not checked by this rule.
CREATE UNIQUE INDEX refresh_tokens_one_active_per_session
    ON refresh_tokens (session_id)
    WHERE consumed_at IS NULL AND revoked_at IS NULL;