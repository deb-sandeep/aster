-- A copy of the study sessions, which the screenshots are matched with. Times
-- have no time zone: like those of the images, they are as on the wall clock
CREATE TABLE study_session (
    id            BIGINT PRIMARY KEY,
    started_at    DATETIME NOT NULL,
    ended_at      DATETIME NOT NULL,
    seconds       INT NOT NULL,
    session_type  VARCHAR(64) NOT NULL,
    topic_id      BIGINT,
    topic         VARCHAR(256),
    subject       VARCHAR(64),
    KEY ix_study_session_started ( started_at ),
    KEY ix_study_session_topic ( topic_id, started_at )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ;
