-- Lab 9: aduce datele de demo la starea initiala (se ruleaza DUPA lab9_auth.sql si lab9_messages.sql)
--
-- Se ruleaza inainte de fiecare demo, cu aplicatia inchisa. Se poate rula de mai multe ori.
-- Atinge doar userii de demo (email @demo.ro): conturile, prieteniile, cererile si mesajele lor.
-- Id-urile userilor de demo raman aceleasi.
--
-- Conturi: ana, bogdan, carmen, dan, elena, florin, gabriela, irina, mihai, ion (parola: parola123).
--
-- Starea initiala importanta pentru demo:
--   ana      : 4 prieteni (bogdan, carmen, dan, irina) -> "Pagina 1 din 2" cu page.size=3
--   gabriela : cerere PENDING primita de la ana        -> o accepta in timpul demo-ului
--   ana      : cerere PENDING primita de la elena
--
-- Prieteniile si cererile sunt aceleasi ca in demo_lab8.sql, deci si rapoartele din Lab 8 dau
-- rezultatele stiute.
--
-- Conversatia ana <-> bogdan are 4 mesaje, in ordinea:
--   10:00  ana    -> bogdan            "Salut, Bogdan!"
--   10:05  bogdan -> ana               "Salut! Ce faci?"              (reply la 10:00)
--   10:10  ana    -> bogdan, carmen    "Iesim diseara?"               (mesaj catre 2 prieteni)
--   10:15  bogdan -> ana, carmen       "Da, la 8!"                    (reply la 10:10)
-- Mesajul carmen -> ana de la 10:12 NU face parte din conversatia ana <-> bogdan.

BEGIN;

-- cod (partea din fata lui @) -> id
CREATE TEMP TABLE demo_ids ON COMMIT DROP AS
SELECT split_part(email, '@', 1) AS cod, id
FROM users
WHERE email LIKE '%@demo.ro';

DO $$
BEGIN
    IF (SELECT count(*) FROM demo_ids) <> 10 THEN
        RAISE EXCEPTION 'Lipsesc userii de demo: ruleaza intai demo_lab8.sql';
    END IF;
END $$;

-- 1. Conturile (necesare daca demo_lab8.sql a recreat userii dupa lab9_auth.sql)
UPDATE users u
SET username = d.cod,
    password = encode(sha256(convert_to('parola123', 'UTF8')), 'hex')
FROM demo_ids d
WHERE u.id = d.id;

-- 2. Sterge tot ce s-a schimbat la teste (destinatarii mesajelor se sterg prin ON DELETE CASCADE)
DELETE FROM messages        WHERE from_id IN (SELECT id FROM demo_ids);
DELETE FROM messages        WHERE id IN (SELECT message_id FROM message_recipients
                                         WHERE to_id IN (SELECT id FROM demo_ids));
DELETE FROM friend_requests WHERE from_id IN (SELECT id FROM demo_ids);
DELETE FROM friend_requests WHERE to_id   IN (SELECT id FROM demo_ids);
DELETE FROM friendships     WHERE id1     IN (SELECT id FROM demo_ids);
DELETE FROM friendships     WHERE id2     IN (SELECT id FROM demo_ids);

-- 3. Prieteniile (id1 < id2 din CHECK, de aceea LEAST / GREATEST)
INSERT INTO friendships(id1, id2, friends_from)
SELECT LEAST(a.id, b.id), GREATEST(a.id, b.id), v.d
FROM (VALUES
    ('ana',    'bogdan',   TIMESTAMP '2026-02-14 18:30'),
    ('ana',    'carmen',   TIMESTAMP '2026-04-03 10:15'),
    ('ana',    'dan',      TIMESTAMP '2026-04-20 21:00'),
    ('ana',    'irina',    TIMESTAMP '2026-10-05 12:45'),
    ('bogdan', 'elena',    TIMESTAMP '2025-11-02 09:00'),
    ('bogdan', 'florin',   TIMESTAMP '2025-12-24 16:20'),
    ('carmen', 'elena',    TIMESTAMP '2026-01-08 11:00'),
    ('carmen', 'florin',   TIMESTAMP '2026-03-19 19:40'),
    ('carmen', 'gabriela', TIMESTAMP '2026-05-30 08:10'),
    ('carmen', 'dan',      TIMESTAMP '2026-07-11 14:00'),
    ('dan',    'elena',    TIMESTAMP '2026-09-03 17:25')
) AS v(x, y, d)
JOIN demo_ids a ON a.cod = v.x
JOIN demo_ids b ON b.cod = v.y;

-- 4. Cererile de prietenie
INSERT INTO friend_requests(from_id, to_id, status, date)
SELECT a.id, b.id, v.s, v.d
FROM (VALUES
    ('bogdan', 'ana',      'APPROVED', TIMESTAMP '2026-02-13 20:00'),
    ('ana',    'carmen',   'APPROVED', TIMESTAMP '2026-04-02 09:30'),
    ('dan',    'ana',      'APPROVED', TIMESTAMP '2026-04-19 22:10'),
    ('ana',    'irina',    'APPROVED', TIMESTAMP '2026-10-04 13:00'),
    ('ana',    'florin',   'REJECTED', TIMESTAMP '2026-01-10 15:00'),
    ('mihai',  'ana',      'REJECTED', TIMESTAMP '2026-09-20 10:05'),
    -- PENDING: gabriela o accepta pe ana in timpul demo-ului
    ('ana',    'gabriela', 'PENDING',  TIMESTAMP '2026-09-12 19:45'),
    ('elena',  'ana',      'PENDING',  TIMESTAMP '2026-11-25 08:50')
) AS v(x, y, s, d)
JOIN demo_ids a ON a.cod = v.x
JOIN demo_ids b ON b.cod = v.y;

-- 5. Mesajele
DO $$
DECLARE
    ana    BIGINT;
    bogdan BIGINT;
    carmen BIGINT;
    m1     BIGINT;
    m3     BIGINT;
    m_id   BIGINT;
BEGIN
    SELECT id INTO ana    FROM demo_ids WHERE cod = 'ana';
    SELECT id INTO bogdan FROM demo_ids WHERE cod = 'bogdan';
    SELECT id INTO carmen FROM demo_ids WHERE cod = 'carmen';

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

COMMIT;

-- Verificare: accounts 10, ana_friends 4, ana_to_gabriela PENDING, elena_to_ana PENDING, messages 5, recipients 7
WITH demo AS (SELECT id, username FROM users WHERE email LIKE '%@demo.ro'),
     ana  AS (SELECT id FROM demo WHERE username = 'ana')
SELECT (SELECT count(*) FROM demo WHERE username IS NOT NULL) AS accounts,
       (SELECT count(*) FROM friendships WHERE id1 = (SELECT id FROM ana))
     + (SELECT count(*) FROM friendships WHERE id2 = (SELECT id FROM ana)) AS ana_friends,
       (SELECT string_agg(status, ',') FROM friend_requests
        WHERE from_id = (SELECT id FROM ana)
          AND to_id = (SELECT id FROM demo WHERE username = 'gabriela')) AS ana_to_gabriela,
       (SELECT string_agg(status, ',') FROM friend_requests
        WHERE from_id = (SELECT id FROM demo WHERE username = 'elena')
          AND to_id = (SELECT id FROM ana)) AS elena_to_ana,
       (SELECT count(*) FROM messages WHERE from_id IN (SELECT id FROM demo)) AS messages,
       (SELECT count(*) FROM message_recipients WHERE to_id IN (SELECT id FROM demo)) AS recipients;
