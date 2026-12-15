-- Lab 8: date de demo pentru rapoarte (se ruleaza DUPA seed_lab8.sql si indexes_lab8.sql)
--
-- Toti userii de demo au email @demo.ro, deci scriptul se poate rula de mai multe ori:
-- la inceput sterge userii de demo (ON DELETE CASCADE sterge si prieteniile / cererile lor).
--
-- Userul principal pentru demo: Ana Popescu (ana@demo.ro).
--
--   R1 (istoric): prietenii in feb, apr (x2), oct 2026; cereri cu toate cele 3 statusuri.
--       Perioada FARA activitate pentru Ana: 2026-06-01 .. 2026-08-31.
--   R3 (sugestii) pentru Ana - prieteni: Bogdan, Carmen, Dan, Irina
--       Elena    -> 3 prieteni comuni (Bogdan, Carmen, Dan)
--       Florin   -> 2 prieteni comuni (Bogdan, Carmen)
--       Gabriela -> 1 prieten comun  (Carmen)
--       Carmen si Dan sunt prieteni intre ei, dar sunt deja prietenii Anei -> nu apar.
--   R4 (statistici) pentru Ana:
--       cereri: APPROVED 4, PENDING 2, REJECTED 2
--       prietenii noi: 2026-02: 1, 2026-04: 2, 2026-10: 1
--   User fara prieteni si fara cereri: Ion Singur (ion@demo.ro).

BEGIN;

DELETE FROM users WHERE email LIKE '%@demo.ro';

INSERT INTO users(first_name, last_name, email) VALUES
    ('Ana',      'Popescu',  'ana@demo.ro'),
    ('Bogdan',   'Ionescu',  'bogdan@demo.ro'),
    ('Carmen',   'Dima',     'carmen@demo.ro'),
    ('Dan',      'Marin',    'dan@demo.ro'),
    ('Elena',    'Stan',     'elena@demo.ro'),
    ('Florin',   'Pop',      'florin@demo.ro'),
    ('Gabriela', 'Toma',     'gabriela@demo.ro'),
    ('Irina',    'Vasile',   'irina@demo.ro'),
    ('Mihai',    'Radu',     'mihai@demo.ro'),
    ('Ion',      'Singur',   'ion@demo.ro');

-- cod (partea din fata lui @) -> id generat de baza de date
CREATE TEMP TABLE demo_ids ON COMMIT DROP AS
SELECT split_part(email, '@', 1) AS cod, id
FROM users
WHERE email LIKE '%@demo.ro';

-- Prietenii (id1 < id2 din CHECK, de aceea LEAST / GREATEST)
INSERT INTO friendships(id1, id2, friends_from)
SELECT LEAST(a.id, b.id), GREATEST(a.id, b.id), v.d
FROM (VALUES
    -- prieteniile Anei
    ('ana',    'bogdan',   TIMESTAMP '2026-02-14 18:30'),
    ('ana',    'carmen',   TIMESTAMP '2026-04-03 10:15'),
    ('ana',    'dan',      TIMESTAMP '2026-04-20 21:00'),
    ('ana',    'irina',    TIMESTAMP '2026-10-05 12:45'),
    -- reteaua prietenilor (pentru R3)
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

-- Cereri de prietenie ale Anei (trimise si primite), toate cele 3 statusuri
INSERT INTO friend_requests(from_id, to_id, status, date)
SELECT a.id, b.id, v.s, v.d
FROM (VALUES
    -- APPROVED: cu o zi inainte de prietenie (ca in seed)
    ('bogdan', 'ana',      'APPROVED', TIMESTAMP '2026-02-13 20:00'),
    ('ana',    'carmen',   'APPROVED', TIMESTAMP '2026-04-02 09:30'),
    ('dan',    'ana',      'APPROVED', TIMESTAMP '2026-04-19 22:10'),
    ('ana',    'irina',    'APPROVED', TIMESTAMP '2026-10-04 13:00'),
    -- REJECTED
    ('ana',    'florin',   'REJECTED', TIMESTAMP '2026-01-10 15:00'),
    ('mihai',  'ana',      'REJECTED', TIMESTAMP '2026-09-20 10:05'),
    -- PENDING (una trimisa, una primita)
    ('ana',    'gabriela', 'PENDING',  TIMESTAMP '2026-09-12 19:45'),
    ('elena',  'ana',      'PENDING',  TIMESTAMP '2026-11-25 08:50')
) AS v(x, y, s, d)
JOIN demo_ids a ON a.cod = v.x
JOIN demo_ids b ON b.cod = v.y;

COMMIT;

ANALYZE users;

-- Verificare 1: id-urile userilor de demo (le notezi pentru testare in GUI)
SELECT id, first_name, last_name, email
FROM users
WHERE email LIKE '%@demo.ro'
ORDER BY id;

-- Verificare 2: istoricul Anei (asa ar trebui sa arate R1 pe tot anul 2026)
-- Fara OR pe coloane diferite: fiecare ramura foloseste un index (id1, id2, from_id, to_id).
WITH me AS (SELECT id FROM users WHERE email = 'ana@demo.ro'),
     events AS (
         SELECT 'FRIENDSHIP' AS tip, friends_from AS data, NULL AS status, id2 AS other
         FROM friendships WHERE id1 = (SELECT id FROM me)
         UNION ALL
         SELECT 'FRIENDSHIP', friends_from, NULL, id1
         FROM friendships WHERE id2 = (SELECT id FROM me)
         UNION ALL
         SELECT 'SENT', date, status, to_id
         FROM friend_requests WHERE from_id = (SELECT id FROM me)
         UNION ALL
         SELECT 'RECEIVED', date, status, from_id
         FROM friend_requests WHERE to_id = (SELECT id FROM me)
     )
SELECT e.tip, e.data, e.status, u.first_name || ' ' || u.last_name AS cu
FROM events e
JOIN users u ON u.id = e.other
ORDER BY e.data;
