-- Kameralar: Ferit'in sistemindeki kameraların kaydı.
CREATE TABLE cameras (
                         id          INTEGER      PRIMARY KEY,
                         name        VARCHAR(100) NOT NULL,
                         latitude    DOUBLE PRECISION,
                         longitude   DOUBLE PRECISION,
                         active      BOOLEAN      NOT NULL DEFAULT TRUE,
                         created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Alarmlar: modelin doğruladığı her yangın/duman tespiti.
CREATE TABLE alerts (
                        id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                        event_id     VARCHAR(64)      UNIQUE,
                        camera_id    INTEGER          NOT NULL REFERENCES cameras (id),
                        type         VARCHAR(10)      NOT NULL CHECK (type IN ('FIRE', 'SMOKE')),
                        confidence   DOUBLE PRECISION NOT NULL CHECK (confidence BETWEEN 0 AND 1),
                        detected_at  TIMESTAMPTZ      NOT NULL,
                        received_at  TIMESTAMPTZ      NOT NULL DEFAULT now(),
                        image_file   VARCHAR(100),
                        status       VARCHAR(20)      NOT NULL DEFAULT 'NEW'
                            CHECK (status IN ('NEW', 'ACKNOWLEDGED', 'FALSE_ALARM')),
                        handled_by   VARCHAR(50),
                        handled_at   TIMESTAMPTZ
);

-- Uygulama alarmları hep "en yeniden eskiye" ve çoğu zaman duruma göre listeleyecek.
CREATE INDEX idx_alerts_received_at ON alerts (received_at DESC);
CREATE INDEX idx_alerts_status_received_at ON alerts (status, received_at DESC);

-- Ferit'in sistemindeki 4 kamera
INSERT INTO cameras (id, name) VALUES
                                   (1, 'North Pine Forest'),
                                   (2, 'West Mountain Valley'),
                                   (3, 'East Misty Ridge'),
                                   (4, 'South Watchtower');