CREATE TABLE note (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    text       VARCHAR(512) NOT NULL,
    created_at DATETIME(3) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
