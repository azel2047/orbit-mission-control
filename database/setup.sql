-- =====================================================================
-- ORBIT — complete database setup (psql script)
--
-- Run from the project root as a PostgreSQL superuser:
--     psql -U postgres -f database/setup.sql
--
-- Creates the application role and database, then applies the schema,
-- constraints/indexes and seed data. Every step is idempotent.
-- Change the role password below (or afterwards with ALTER ROLE) and put the
-- same value in ORBIT_DB_PASSWORD.
-- =====================================================================

\set ON_ERROR_STOP on

SELECT 'CREATE ROLE orbit LOGIN PASSWORD ''orbit_dev_pw'''
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'orbit')\gexec

SELECT 'CREATE DATABASE orbit_mission_control OWNER orbit ENCODING ''UTF8'''
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'orbit_mission_control')\gexec

\connect orbit_mission_control
SET ROLE orbit;

\ir ../src/main/resources/db/migration/V1__initial_schema.sql
\ir ../src/main/resources/db/migration/V2__constraints_and_indexes.sql
\ir ../src/main/resources/db/migration/V3__seed_data.sql
\ir ../src/main/resources/db/migration/V4__nasa_integration_tables.sql

RESET ROLE;
\echo 'ORBIT database ready: orbit_mission_control'
