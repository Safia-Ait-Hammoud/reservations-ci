CREATE TABLE soumission (
                            id BIGSERIAL PRIMARY KEY,
                            projet VARCHAR(100) NOT NULL,
                            revision VARCHAR(20) NOT NULL,
                            commit_sha VARCHAR(40) NOT NULL,
                            statut VARCHAR(20) NOT NULL,
                            build_number INT,
                            image_digest VARCHAR(100),
                            UNIQUE (projet, revision)
);