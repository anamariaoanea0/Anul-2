ALTER TABLE users
ADD COLUMN username VARCHAR(50) UNIQUE,
ADD COLUMN password VARCHAR(100);

UPDATE users
SET username = LOWER(first_name), password = '123'
WHERE username IS NULL;

ALTER TABLE users
ALTER COLUMN username SET NOT NULL,
ALTER COLUMN password SET NOT NULL;

CREATE TABLE messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id BIGINT NOT NULL,
    text TEXT NOT NULL,
    date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reply_to BIGINT NULL,
    FOREIGN KEY (from_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (reply_to) REFERENCES messages(id) ON DELETE SET NULL
);

CREATE TABLE message_recipients (
    message_id BIGINT NOT NULL,
    to_id BIGINT NOT NULL,
    PRIMARY KEY (message_id, to_id),
    FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE,
    FOREIGN KEY (to_id) REFERENCES users(id) ON DELETE CASCADE
);