-- How much speech a model wrote down. Null for other requests
ALTER TABLE ai_attempt ADD COLUMN audio_ms BIGINT ;
ALTER TABLE usage_day ADD COLUMN audio_ms BIGINT NOT NULL DEFAULT 0 ;
