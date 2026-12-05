-- Lab 7: tabela pentru cererile de prietenie

CREATE TABLE IF NOT EXISTS friend_requests (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    to_id   BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status  VARCHAR(10) NOT NULL DEFAULT 'PENDING'
            CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    date    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (from_id <> to_id)
);

-- Verificare (demo): cererile cu numele utilizatorilor si statusul
-- SELECT r.id, uf.first_name || ' ' || uf.last_name AS de_la,
--        ut.first_name || ' ' || ut.last_name AS catre, r.status, r.date
-- FROM friend_requests r
-- JOIN users uf ON uf.id = r.from_id
-- JOIN users ut ON ut.id = r.to_id
-- ORDER BY r.id;
