-- Lab 8: seed cu volum mare (cerinta profesorului)
--   users >= 500.000, friendships >= 5.000.000, friend_requests >= 1.000.000
-- Adaptat dupa scriptul profesorului: tabela users are si coloana email.
--
-- ATENTIE: TRUNCATE sterge TOATE datele din cele 3 tabele.
-- RESTART IDENTITY e necesar: scriptul presupune ca id-urile userilor sunt exact 1..500000.
-- Datele de demo (user fara prieteni etc.) se adauga DUPA seed, cu sql/demo_lab8.sql.

BEGIN;

TRUNCATE friend_requests, friendships, users RESTART IDENTITY CASCADE;

-- 1. Users (email unic, ca sa treaca si de UserValidator: contine '@')
INSERT INTO users(first_name, last_name, email)
SELECT 'First' || i, 'Last' || i, 'user' || i || '@seed.ro'
FROM generate_series(1, 500000) AS i;

-- 2. Friendships: perechi aleatoare, id1 < id2, duplicatele sunt ignorate
INSERT INTO friendships(id1, id2, friends_from)
SELECT LEAST(a, b), GREATEST(a, b), now() - random() * interval '3 years'
FROM (SELECT 1 + floor(random() * 500000)::bigint AS a,
             1 + floor(random() * 500000)::bigint AS b
      FROM generate_series(1, 5500000)) AS pairs
WHERE a <> b
ON CONFLICT DO NOTHING;

-- 3a. Cereri APPROVED: 200k, fiecare corespunde unei prietenii existente
INSERT INTO friend_requests(from_id, to_id, status, date)
SELECT CASE WHEN flip THEN id1 ELSE id2 END,
       CASE WHEN flip THEN id2 ELSE id1 END,
       'APPROVED',
       friends_from - interval '1 day'
FROM (SELECT id1, id2, friends_from, random() < 0.5 AS flip
      FROM friendships
      ORDER BY random()
      LIMIT 200000) AS f;

-- 3b. Cereri PENDING / REJECTED: ~800k, doar intre ne-prieteni, una per pereche
INSERT INTO friend_requests(from_id, to_id, status, date)
SELECT a, b,
       CASE WHEN random() < 0.7 THEN 'PENDING' ELSE 'REJECTED' END,
       now() - random() * interval '1 year'
FROM (
    SELECT DISTINCT ON (LEAST(a, b), GREATEST(a, b)) a, b
    FROM (SELECT 1 + floor(random() * 500000)::bigint AS a,
                 1 + floor(random() * 500000)::bigint AS b
          FROM generate_series(1, 820000)) AS pairs
    WHERE a <> b
) AS p
WHERE NOT EXISTS (SELECT 1 FROM friendships f
                  WHERE f.id1 = LEAST(p.a, p.b) AND f.id2 = GREATEST(p.a, p.b));

COMMIT;

-- Indexuri: fara ele, chiar si un WHERE id2 = ? sau WHERE to_id = ? scaneaza tot tabelul.
-- (id1 e acoperit de cheia primara (id1, id2) - de verificat cu \d friendships)
CREATE INDEX IF NOT EXISTS friendships_id2_idx ON friendships(id2);
CREATE INDEX IF NOT EXISTS friend_requests_to_status_idx ON friend_requests(to_id, status);
CREATE INDEX IF NOT EXISTS friend_requests_from_idx ON friend_requests(from_id);

-- Statistici pentru planner dupa inserarea in masa
ANALYZE users;
ANALYZE friendships;
ANALYZE friend_requests;

-- Verificare: trebuie >= 500000 / 5000000 / 1000000
SELECT (SELECT count(*) FROM users)           AS users,
       (SELECT count(*) FROM friendships)     AS friendships,
       (SELECT count(*) FROM friend_requests) AS requests;
