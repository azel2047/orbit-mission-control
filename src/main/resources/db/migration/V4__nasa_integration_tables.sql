-- =====================================================================
-- ORBIT — V4: NASA & JPL Real Astronomical Data Tables (idempotent)
-- Preserves all 7 primary application tables untouched.
-- Uses unique external identifiers to support PostgreSQL UPSERTs.
-- =====================================================================

CREATE TABLE IF NOT EXISTS nasa_apod_entries (
    apod_id        BIGSERIAL    PRIMARY KEY,
    external_id    VARCHAR(64)  NOT NULL UNIQUE,   -- e.g. '2026-12-08'
    apod_date      DATE         NOT NULL UNIQUE,
    title          VARCHAR(255) NOT NULL,
    explanation    TEXT,
    media_type     VARCHAR(30),
    image_url      TEXT,
    hd_image_url   TEXT,
    copyright      TEXT,
    data_source    VARCHAR(80)  NOT NULL DEFAULT 'NASA APOD (science.nasa.gov)',
    source_url     TEXT,
    retrieved_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS nasa_asteroids (
    asteroid_id           BIGSERIAL     PRIMARY KEY,
    external_id           VARCHAR(64)   NOT NULL UNIQUE,   -- NASA NeoWs ID or JPL SPK-ID
    name                  VARCHAR(150)  NOT NULL,
    designation           VARCHAR(100),
    orbit_class           VARCHAR(80),
    diameter_min_km       NUMERIC(12,5),
    diameter_max_km       NUMERIC(12,5),
    relative_velocity_kps NUMERIC(12,4),
    miss_distance_km      NUMERIC(20,2),
    close_approach_date   DATE,
    potentially_hazardous BOOLEAN       NOT NULL DEFAULT FALSE,
    orbital_period_days   NUMERIC(15,4),
    eccentricity          NUMERIC(10,6),
    semi_major_axis_au    NUMERIC(12,6),
    data_source           VARCHAR(80)   NOT NULL DEFAULT 'NASA NeoWs / JPL SBDB',
    source_url            TEXT,
    retrieved_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS nasa_planetary_positions (
    position_id       BIGSERIAL     PRIMARY KEY,
    external_id       VARCHAR(80)   NOT NULL UNIQUE,   -- e.g. '499:2026-12-08'
    body_code         VARCHAR(20)   NOT NULL,          -- JPL Horizons COMMAND id (e.g. '499')
    body_name         VARCHAR(100)  NOT NULL,
    observation_date  DATE          NOT NULL,
    right_ascension   VARCHAR(40),
    declination       VARCHAR(40),
    distance_au       NUMERIC(16,8),
    distance_km       NUMERIC(20,2),
    range_rate_kps    NUMERIC(12,4),
    data_source       VARCHAR(80)   NOT NULL DEFAULT 'NASA JPL Horizons',
    source_url        TEXT,
    retrieved_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS nasa_exoplanets (
    exoplanet_id      BIGSERIAL     PRIMARY KEY,
    external_id       VARCHAR(120)  NOT NULL UNIQUE,   -- pl_name
    planet_name       VARCHAR(120)  NOT NULL,
    host_star         VARCHAR(120),
    radius_earth      NUMERIC(12,4),
    mass_earth        NUMERIC(14,4),
    orbital_period_d  NUMERIC(16,6),
    discovery_year    INTEGER,
    discovery_method  VARCHAR(100),
    data_source       VARCHAR(80)   NOT NULL DEFAULT 'NASA Exoplanet Archive',
    source_url        TEXT,
    retrieved_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS nasa_sync_logs (
    sync_id         BIGSERIAL    PRIMARY KEY,
    service_name    VARCHAR(60)  NOT NULL,
    status          VARCHAR(30)  NOT NULL,   -- SUCCESS, FAILED, RATE_LIMITED, OFFLINE
    records_synced  INTEGER      NOT NULL DEFAULT 0,
    duration_ms     BIGINT       NOT NULL DEFAULT 0,
    error_message   TEXT,
    synced_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_nasa_apod_date          ON nasa_apod_entries (apod_date DESC);
CREATE INDEX IF NOT EXISTS idx_nasa_asteroids_approach ON nasa_asteroids (close_approach_date ASC);
CREATE INDEX IF NOT EXISTS idx_nasa_positions_body     ON nasa_planetary_positions (body_code, observation_date DESC);
CREATE INDEX IF NOT EXISTS idx_nasa_exoplanets_year    ON nasa_exoplanets (discovery_year DESC);
CREATE INDEX IF NOT EXISTS idx_nasa_sync_service_time  ON nasa_sync_logs (service_name, synced_at DESC);
