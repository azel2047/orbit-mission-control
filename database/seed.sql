-- =====================================================================
-- ORBIT — (re)apply demonstration seed data only
--
--     psql -U orbit -d orbit_mission_control -f database/seed.sql
--
-- Idempotent: existing rows (matched by natural keys) are left untouched.
-- =====================================================================
\set ON_ERROR_STOP on
\ir ../src/main/resources/db/migration/V3__seed_data.sql
