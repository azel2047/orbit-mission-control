-- =====================================================================
-- ORBIT — Orbital Research & Beyond Interstellar Tracking
-- V1: Initial schema (PostgreSQL 13+)
-- Idempotent: safe to execute more than once.
-- =====================================================================

-- ---------------------------------------------------------------------
-- users — application accounts (ADMIN / OPERATOR / VIEWER)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    user_id               BIGSERIAL    PRIMARY KEY,
    username              VARCHAR(50)  NOT NULL UNIQUE,
    password              VARCHAR(255) NOT NULL,              -- BCrypt hash, never plaintext
    full_name             VARCHAR(100) NOT NULL,
    email                 VARCHAR(120) UNIQUE,
    role                  VARCHAR(30)  NOT NULL,
    is_active             BOOLEAN      DEFAULT TRUE,
    must_change_password  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at            TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- astronauts
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS astronauts (
    astronaut_id      BIGSERIAL    PRIMARY KEY,
    full_name         VARCHAR(100) NOT NULL,
    nationality       VARCHAR(50),
    gender            VARCHAR(20),
    date_of_birth     DATE,
    specialization    VARCHAR(100),
    experience_years  INTEGER      DEFAULT 0,
    medical_status    VARCHAR(30),
    status            VARCHAR(30)  DEFAULT 'AVAILABLE',
    created_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- spacecrafts
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS spacecrafts (
    spacecraft_id       BIGSERIAL     PRIMARY KEY,
    spacecraft_name     VARCHAR(100)  NOT NULL,
    model               VARCHAR(100),
    manufacturer        VARCHAR(100),
    capacity            INTEGER       NOT NULL,
    fuel_capacity       NUMERIC(15,2),
    launch_count        INTEGER       DEFAULT 0,
    operational_status  VARCHAR(30),
    description         TEXT,
    created_at          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- planets — exploration destinations (scientific reference data)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS planets (
    planet_id            BIGSERIAL     PRIMARY KEY,
    planet_name          VARCHAR(100)  NOT NULL,
    planet_type          VARCHAR(50),
    distance_from_earth  NUMERIC(20,2),   -- kilometres (approximate mean)
    gravity              NUMERIC(10,4),   -- m/s² at surface / 1-bar level
    diameter             NUMERIC(15,2),   -- kilometres (equatorial)
    atmosphere           TEXT,
    description          TEXT,
    exploration_status   VARCHAR(30)
);

-- ---------------------------------------------------------------------
-- missions
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS missions (
    mission_id      BIGSERIAL     PRIMARY KEY,
    mission_code    VARCHAR(30)   NOT NULL UNIQUE,
    mission_name    VARCHAR(150)  NOT NULL,
    spacecraft_id   BIGINT        REFERENCES spacecrafts(spacecraft_id) ON DELETE RESTRICT,
    planet_id       BIGINT        NOT NULL REFERENCES planets(planet_id) ON DELETE RESTRICT,
    created_by      BIGINT        REFERENCES users(user_id) ON DELETE SET NULL,
    mission_type    VARCHAR(50),
    launch_date     DATE,
    return_date     DATE,
    mission_status  VARCHAR(30)   DEFAULT 'PLANNED',
    priority        VARCHAR(20),
    objectives      TEXT,
    budget          NUMERIC(18,2),
    created_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- mission_crews — resolves astronauts M:N missions
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mission_crews (
    crew_id       BIGSERIAL    PRIMARY KEY,
    mission_id    BIGINT       NOT NULL REFERENCES missions(mission_id) ON DELETE CASCADE,
    astronaut_id  BIGINT       NOT NULL REFERENCES astronauts(astronaut_id) ON DELETE RESTRICT,
    crew_role     VARCHAR(50),
    assigned_at   TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- mission_logs
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mission_logs (
    log_id       BIGSERIAL     PRIMARY KEY,
    mission_id   BIGINT        NOT NULL REFERENCES missions(mission_id) ON DELETE CASCADE,
    created_by   BIGINT        REFERENCES users(user_id) ON DELETE SET NULL,
    log_date     TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    log_type     VARCHAR(50),
    severity     VARCHAR(30),
    title        VARCHAR(150),
    description  TEXT
);

-- ---------------------------------------------------------------------
-- missions.updated_at maintenance
-- ---------------------------------------------------------------------
CREATE OR REPLACE FUNCTION orbit_touch_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at := CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_missions_updated_at ON missions;
CREATE TRIGGER trg_missions_updated_at
    BEFORE UPDATE ON missions
    FOR EACH ROW EXECUTE FUNCTION orbit_touch_updated_at();
