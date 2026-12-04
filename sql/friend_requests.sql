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

-- SELECT * FROM friend_requests ORDER BY id;
