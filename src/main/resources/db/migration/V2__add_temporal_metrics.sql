-- Ferit'in zamansal analizinden gelen ek metrikler
ALTER TABLE alerts
    ADD COLUMN persistence_hits      INTEGER,
    ADD COLUMN window_size           INTEGER,
    ADD COLUMN growth_ratio          DOUBLE PRECISION,
    ADD COLUMN time_to_detection_sec DOUBLE PRECISION;