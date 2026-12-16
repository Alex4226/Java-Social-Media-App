-- Lab 9: mesaje (chat)
--
-- Se ruleaza DUPA lab9_auth.sql. Se poate rula de mai multe ori (IF NOT EXISTS).
--
-- messages           : un rand pentru fiecare mesaj (expeditorul, textul, data, mesajul la care raspunde)
-- message_recipients : un rand pentru fiecare destinatar al unui mesaj (un mesaj poate avea mai multi)

BEGIN;

CREATE TABLE IF NOT EXISTS messages (
    id       BIGINT    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id  BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text     TEXT      NOT NULL CHECK (length(btrim(text)) > 0),
    date     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- mesajul la care raspunde (NULL la un mesaj nou); daca mesajul original dispare, raspunsul ramane
    reply_to BIGINT    REFERENCES messages(id) ON DELETE SET NULL
);

CREATE TABLE IF NOT EXISTS message_recipients (
    message_id BIGINT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    to_id      BIGINT NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    PRIMARY KEY (message_id, to_id)
);

-- Conversatia lui X cu Y: mesajele trimise de X sau de Y ...
CREATE INDEX IF NOT EXISTS messages_from_idx ON messages (from_id);
-- ... si mesajele primite de un user (cheia primara incepe cu message_id, deci nu ajuta la to_id)
CREATE INDEX IF NOT EXISTS message_recipients_to_idx ON message_recipients (to_id, message_id);

COMMIT;
