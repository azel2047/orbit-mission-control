# ORBIT — PostgreSQL Database Design

## Database Name

`orbit_mission_control` (UTF-8 encoding, owned by role `orbit`).

## Schema Migrations

Located in `src/main/resources/db/migration/` and applied idempotently either via `database/setup.sql` or automatically on startup by `MigrationRunner`:

1. **`V1__initial_schema.sql`** — Creates the 7 domain tables (`users`, `astronauts`, `spacecrafts`, `planets`, `missions`, `mission_crews`, `mission_logs`), foreign keys, sequences (`BIGSERIAL`), defaults, and the `trg_missions_updated_at` trigger.
2. **`V2__constraints_and_indexes.sql`** — Adds domain `CHECK` constraints (roles, mission/astronaut/spacecraft/medical statuses, priority, log severity, `return_date >= launch_date`, non-negative capacities/budgets), unique constraints (`mission_crews(mission_id, astronaut_id)`, `spacecrafts(spacecraft_name)`, `planets(planet_name)`), and indexes on every foreign key and high-frequency filter column.
3. **`V3__seed_data.sql`** — Idempotent demonstration data using `ON CONFLICT DO NOTHING` / `WHERE NOT EXISTS`.
4. **`V4__nasa_integration_tables.sql`** — Adds 5 supporting tables for real NASA & JPL astronomical data (`nasa_apod_entries`, `nasa_asteroids`, `nasa_planetary_positions`, `nasa_exoplanets`, `nasa_sync_logs`) with unique `external_id` constraints for idempotent PostgreSQL `ON CONFLICT ... DO UPDATE` UPSERTs.

## Data Provenance

- **Real Live Astronomical Data (`nasa_*`)**: Retrieved directly from official NASA & JPL endpoints (NASA APOD WordPress endpoint, NASA NeoWs, NASA JPL Horizons, NASA JPL SBDB, and NASA Exoplanet Archive Caltech/IPAC TAP).
- **Scientific Reference Data (`planets`)**: Approximate physical figures (mean distance from Earth in km, surface/1-bar gravity in m/s², equatorial diameter in km, atmosphere) for Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, Neptune, Moon, Europa, Titan, Bennu, Sun, and Proxima Centauri b.
- **Fictional Simulation Data (`spacecrafts`, `astronauts`, `missions`, `mission_crews`, `mission_logs`, and spacecraft telemetry)**: Fictional aerospace scenarios (e.g., `ARES-01`, `LUNA-02`, `TITAN-01`, `EUROPA-03`, `SOLARIS-05`). These are **not** real NASA or agency records.

## Security & Integrity

- Passwords in `users.password` are stored exclusively as BCrypt hashes (`$2a$10$...`).
- All SQL statements in `com.orbit.dao.jdbc` use parameterized `PreparedStatement` queries.
- Multi-table workflows (creating a mission + initial log, transitioning mission status + launch count + astronaut status + log, assigning/removing crew + astronaut status + log) execute inside JDBC transactions managed by `Database.inTransaction(...)`.
