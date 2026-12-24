CREATE TABLE note (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    text         VARCHAR(512) NOT NULL,
    author       VARCHAR(64) NOT NULL,
    done         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   DATETIME(3) NOT NULL,
    done_at      DATETIME(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
