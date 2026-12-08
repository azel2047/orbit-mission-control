-- =====================================================================
-- ORBIT — V2: Domain constraints and indexes
-- Idempotent: constraints are added only when absent.
-- =====================================================================

DO $$
BEGIN
    -- users ------------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_users_role') THEN
        ALTER TABLE users ADD CONSTRAINT chk_users_role
            CHECK (role IN ('ADMIN', 'OPERATOR', 'VIEWER'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_users_username_len') THEN
        ALTER TABLE users ADD CONSTRAINT chk_users_username_len
            CHECK (char_length(username) >= 3);
    END IF;

    -- astronauts -------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_astronauts_experience') THEN
        ALTER TABLE astronauts ADD CONSTRAINT chk_astronauts_experience
            CHECK (experience_years >= 0 AND experience_years <= 60);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_astronauts_status') THEN
        ALTER TABLE astronauts ADD CONSTRAINT chk_astronauts_status
            CHECK (status IN ('AVAILABLE', 'ON_MISSION', 'TRAINING', 'MEDICAL_LEAVE', 'RETIRED'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_astronauts_medical') THEN
        ALTER TABLE astronauts ADD CONSTRAINT chk_astronauts_medical
            CHECK (medical_status IS NULL OR medical_status IN ('FIT', 'MONITORING', 'UNFIT'));
    END IF;

    -- spacecrafts ------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_spacecrafts_name') THEN
        ALTER TABLE spacecrafts ADD CONSTRAINT uq_spacecrafts_name UNIQUE (spacecraft_name);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_spacecrafts_capacity') THEN
        ALTER TABLE spacecrafts ADD CONSTRAINT chk_spacecrafts_capacity
            CHECK (capacity >= 0 AND capacity <= 100);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_spacecrafts_launch_count') THEN
        ALTER TABLE spacecrafts ADD CONSTRAINT chk_spacecrafts_launch_count CHECK (launch_count >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_spacecrafts_fuel') THEN
        ALTER TABLE spacecrafts ADD CONSTRAINT chk_spacecrafts_fuel
            CHECK (fuel_capacity IS NULL OR fuel_capacity >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_spacecrafts_status') THEN
        ALTER TABLE spacecrafts ADD CONSTRAINT chk_spacecrafts_status
            CHECK (operational_status IS NULL OR operational_status IN
                   ('OPERATIONAL', 'MAINTENANCE', 'IN_DEVELOPMENT', 'RETIRED'));
    END IF;

    -- planets ----------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_planets_name') THEN
        ALTER TABLE planets ADD CONSTRAINT uq_planets_name UNIQUE (planet_name);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_planets_positive') THEN
        ALTER TABLE planets ADD CONSTRAINT chk_planets_positive
            CHECK ((distance_from_earth IS NULL OR distance_from_earth >= 0)
               AND (gravity IS NULL OR gravity >= 0)
               AND (diameter IS NULL OR diameter >= 0));
    END IF;

    -- missions ---------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_missions_status') THEN
        ALTER TABLE missions ADD CONSTRAINT chk_missions_status
            CHECK (mission_status IN ('PLANNED', 'PREPARATION', 'READY', 'IN_PROGRESS',
                                      'COMPLETED', 'CANCELLED', 'FAILED'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_missions_priority') THEN
        ALTER TABLE missions ADD CONSTRAINT chk_missions_priority
            CHECK (priority IS NULL OR priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_missions_dates') THEN
        ALTER TABLE missions ADD CONSTRAINT chk_missions_dates
            CHECK (return_date IS NULL OR launch_date IS NULL OR return_date >= launch_date);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_missions_budget') THEN
        ALTER TABLE missions ADD CONSTRAINT chk_missions_budget CHECK (budget IS NULL OR budget >= 0);
    END IF;

    -- mission_crews ----------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_mission_crews_mission_astronaut') THEN
        ALTER TABLE mission_crews ADD CONSTRAINT uq_mission_crews_mission_astronaut
            UNIQUE (mission_id, astronaut_id);
    END IF;

    -- mission_logs -----------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_mission_logs_severity') THEN
        ALTER TABLE mission_logs ADD CONSTRAINT chk_mission_logs_severity
            CHECK (severity IN ('INFO', 'WARNING', 'CRITICAL', 'SUCCESS'));
    END IF;
END
$$;

-- Indexes on foreign keys and common filters ---------------------------
CREATE INDEX IF NOT EXISTS idx_missions_spacecraft     ON missions (spacecraft_id);
CREATE INDEX IF NOT EXISTS idx_missions_planet         ON missions (planet_id);
CREATE INDEX IF NOT EXISTS idx_missions_created_by     ON missions (created_by);
CREATE INDEX IF NOT EXISTS idx_missions_status         ON missions (mission_status);
CREATE INDEX IF NOT EXISTS idx_missions_launch_date    ON missions (launch_date);
CREATE INDEX IF NOT EXISTS idx_mission_crews_astronaut ON mission_crews (astronaut_id);
CREATE INDEX IF NOT EXISTS idx_mission_logs_mission    ON mission_logs (mission_id);
CREATE INDEX IF NOT EXISTS idx_mission_logs_created_by ON mission_logs (created_by);
CREATE INDEX IF NOT EXISTS idx_mission_logs_date       ON mission_logs (log_date DESC);
CREATE INDEX IF NOT EXISTS idx_mission_logs_severity   ON mission_logs (severity);
CREATE INDEX IF NOT EXISTS idx_astronauts_status       ON astronauts (status);
CREATE INDEX IF NOT EXISTS idx_astronauts_name_lower   ON astronauts (lower(full_name));
CREATE INDEX IF NOT EXISTS idx_users_role              ON users (role);
