-- Lab 9: date de demo pentru chat (se ruleaza DUPA lab9_auth.sql si lab9_messages.sql)
--
-- Se poate rula de mai multe ori: sterge intai mesajele trimise de ana, bogdan si carmen.
--
-- Conversatia ana <-> bogdan trebuie sa aiba 4 mesaje, in ordinea:
--   10:00  ana    -> bogdan            "Salut, Bogdan!"
--   10:05  bogdan -> ana               "Salut! Ce faci?"              (reply la 10:00)
--   10:10  ana    -> bogdan, carmen    "Iesim diseara?"               (mesaj catre 2 prieteni)
--   10:15  bogdan -> ana, carmen       "Da, la 8!"                    (reply la 10:10)
-- Mesajul carmen -> ana de la 10:12 NU face parte din conversatia ana <-> bogdan.

DO $$
DECLARE
    ana    BIGINT;
    bogdan BIGINT;
    carmen BIGINT;
    m1     BIGINT;
    m3     BIGINT;
    m_id   BIGINT;
BEGIN
    SELECT id INTO ana    FROM users WHERE username = 'ana';
    SELECT id INTO bogdan FROM users WHERE username = 'bogdan';
    SELECT id INTO carmen FROM users WHERE username = 'carmen';

    DELETE FROM messages WHERE from_id IN (ana, bogdan, carmen);

    INSERT INTO messages(from_id, text, date) VALUES (ana, 'Salut, Bogdan!', '2026-12-16 10:00')
        RETURNING id INTO m1;
    INSERT INTO message_recipients(message_id, to_id) VALUES (m1, bogdan);

    INSERT INTO messages(from_id, text, date, reply_to) VALUES (bogdan, 'Salut! Ce faci?', '2026-12-16 10:05', m1)
        RETURNING id INTO m_id;
    INSERT INTO message_recipients(message_id, to_id) VALUES (m_id, ana);

    INSERT INTO messages(from_id, text, date) VALUES (ana, 'Iesim diseara?', '2026-12-16 10:10')
        RETURNING id INTO m3;
    INSERT INTO message_recipients(message_id, to_id) VALUES (m3, bogdan), (m3, carmen);

    INSERT INTO messages(from_id, text, date) VALUES (carmen, 'Doar pentru Ana', '2026-12-16 10:12')
        RETURNING id INTO m_id;
    INSERT INTO message_recipients(message_id, to_id) VALUES (m_id, ana);

    INSERT INTO messages(from_id, text, date, reply_to) VALUES (bogdan, 'Da, la 8!', '2026-12-16 10:15', m3)
        RETURNING id INTO m_id;
    INSERT INTO message_recipients(message_id, to_id) VALUES (m_id, ana), (m_id, carmen);
END $$;

-- Verificare: 5 mesaje, 7 destinatari
SELECT (SELECT count(*) FROM messages)           AS messages,
       (SELECT count(*) FROM message_recipients) AS recipients;
