ALTER TABLE users
    ADD COLUMN display_name VARCHAR(255),
    ADD COLUMN picture_url VARCHAR(2048),
    ADD COLUMN member_number INTEGER;

WITH shuffled_numbers AS (
    SELECT n, row_number() OVER (ORDER BY random()) AS position
FROM generate_series(100, 999) AS n
    ),
    numbered_users AS (
SELECT id, row_number() OVER (ORDER BY created_at) AS position
FROM users
    )
UPDATE users
SET member_number = shuffled_numbers.n
    FROM numbered_users
JOIN shuffled_numbers ON shuffled_numbers.position = numbered_users.position
WHERE users.id = numbered_users.id;

ALTER TABLE users ALTER COLUMN member_number SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT users_member_number_key UNIQUE (member_number);