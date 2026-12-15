-- Lab 8: indexuri pentru cautarea userilor dupa nume (destinatarul unei cereri).
-- Ruleaza o singura data pe baza socialnetwork (dureaza cateva secunde).
--
-- Indexul e pe expresia lower(first_name || ' ' || last_name).
-- text_pattern_ops permite folosirea indexului la LIKE 'prefix%'.
-- Query-ul din Java trebuie sa foloseasca EXACT aceeasi expresie, altfel indexul e ignorat:
--   WHERE lower(first_name || ' ' || last_name) LIKE ?
--   LIMIT ?
-- Fara ORDER BY: cu LIMIT, scanarea indexului se opreste dupa primele 20 de potriviri
-- (un ORDER BY pe expresie ar obliga sortarea tuturor potrivirilor, la prefixul 'f' = 500k).

CREATE INDEX IF NOT EXISTS users_full_name_idx
    ON users (lower(first_name || ' ' || last_name) text_pattern_ops);

ANALYZE users;

-- Verificare: trebuie sa apara "Index Scan using users_full_name_idx" (sau Bitmap Index Scan), nu "Seq Scan".
EXPLAIN ANALYZE
SELECT id, first_name, last_name, email
FROM users
WHERE lower(first_name || ' ' || last_name) LIKE 'first12%'
LIMIT 20;
