-- Lab 9: conturi de autentificare (username unic + parola ca hash SHA-256)
--
-- Se ruleaza DUPA seed_lab8.sql, indexes_lab8.sql si demo_lab8.sql.
-- Scriptul se poate rula de mai multe ori (IF NOT EXISTS + UPDATE).
--
-- Parola se pastreaza ca hash SHA-256 in hex (64 de caractere, litere mici),
-- exact ce produce in Java MessageDigest("SHA-256") + HexFormat.of().formatHex(...).
--
-- Conturi:
--   useri din seed : username = 'user' || id      (ex. user9833),  parola: parola123
--   useri demo     : username = partea dinainte de '@' din email (ana, bogdan, ...), parola: parola123
--
-- Coloanele raman NULL-abile: un user adaugat din fereastra de administrare (fara cont)
-- nu se poate autentifica, dar nu strica nimic. UNIQUE permite mai multe valori NULL.

BEGIN;

ALTER TABLE users ADD COLUMN IF NOT EXISTS username VARCHAR(50);
ALTER TABLE users ADD COLUMN IF NOT EXISTS password CHAR(64);

-- 1. Toti userii (500k): username din id, aceeasi parola
UPDATE users
SET username = 'user' || id,
    password = encode(sha256(convert_to('parola123', 'UTF8')), 'hex');

-- 2. Userii demo: username scurt (ana@demo.ro -> ana)
UPDATE users
SET username = split_part(email, '@', 1)
WHERE email LIKE '%@demo.ro';

-- 3. Unicitate (creeaza si indexul folosit la login: WHERE username = ?)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'users_username_key') THEN
        ALTER TABLE users ADD CONSTRAINT users_username_key UNIQUE (username);
    END IF;
END $$;

COMMIT;

-- UPDATE-ul pe 500k randuri lasa versiuni vechi ale randurilor; le curatam si refacem statisticile.
-- ATENTIE: VACUUM nu poate rula intr-o tranzactie. In pgAdmin tot scriptul pleaca intr-un singur
-- bloc, deci randul de mai jos se SELECTEAZA si se ruleaza SINGUR (F5 pe selectie), dupa COMMIT.
-- VACUUM ANALYZE users;

-- Verificare
SELECT id, first_name, last_name, username, password
FROM users
WHERE username IN ('ana', 'bogdan', 'user9833');
