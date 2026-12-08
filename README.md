# ORBIT — Orbital Research & Beyond Interstellar Tracking

A native Java 21 + JavaFX 21 desktop Space Mission Control Management System backed by PostgreSQL and explicit JDBC DAOs.

---

## 1. Project Overview & Objectives

ORBIT simulates a professional deep-space mission operations center with a minimalist dark aerospace editorial interface. It provides end-to-end persistence and business-rule enforcement across:

- **Mission Control** — Full mission lifecycle (`PLANNED → PREPARATION → READY → IN_PROGRESS → COMPLETED / FAILED / CANCELLED`), search, filtering, sorting, pagination, and editorial detail inspection.
- **Astronaut Corps** — Personnel profiles, medical certification, availability tracking, specializations, and mission history.
- **Spacecraft Fleet** — Vehicle catalog, technical specifications, operational status, crew capacity, and launch history.
- **Planetary Exploration** — Celestial destination catalog with scientific reference data clearly distinguished from fictional ORBIT simulation records.
- **Crew Assignment** — Transactional crew allocation enforcing availability, spacecraft capacity, duplicate prevention, and overlapping-schedule checks.
- **Live Data Center (Real NASA & JPL APIs)** — Real-time Astronomy Picture of the Day (`science.nasa.gov/wp-json/wp/v2/apod-basic`), Near-Earth Asteroids (`NASA NeoWs`), geocentric planetary ephemerides (`NASA JPL Horizons`), small-body orbital database (`NASA JPL SBDB`), and confirmed exoplanets (`NASA Exoplanet Archive`), persisted in PostgreSQL via UPSERT with offline cache fallback and API health monitoring.
- **Live Operations & Mission Logs** — Chronological operational timeline with `INFO`, `WARNING`, `CRITICAL`, and `SUCCESS` severity levels.
- **Reports & CSV Export** — JavaFX analytical charts (mission status distribution, spacecraft utilization, astronaut participation) and CSV exports.
- **User Management & RBAC** — BCrypt-authenticated accounts with `ADMIN`, `OPERATOR`, and `VIEWER` roles.

---

## 2. Technology Stack

| Component | Technology |
|---|---|
| Language | Java 21 LTS |
| Desktop UI | JavaFX 21 (`javafx-controls`, `javafx-fxml`, JavaFX Charts, CSS) |
| Build & Packaging | Maven 3.9 (`maven-shade-plugin`, `javafx-maven-plugin`) |
| Database | PostgreSQL (JDBC driver `42.7.4`) |
| Architecture | MVC + Explicit DAO (JDBC) + Service Layer |
| Password Hashing | BCrypt (`jbcrypt`) |
| Logging | SLF4J + Logback |
| Testing | JUnit 5 |
| Typography | Bundled Inter & JetBrains Mono |
| Imagery | Bundled NASA Public-Domain Imagery (offline, no runtime external URLs) |

---

## 3. Architecture & Database Schema

- Architecture details: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- Entity Relationship Diagram (Mermaid): [docs/ERD.md](docs/ERD.md)
- Database design & constraints: [docs/DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md)
- End-user guide: [docs/USER_GUIDE.md](docs/USER_GUIDE.md)

The PostgreSQL database `orbit_mission_control` defines 7 primary application tables (`users`, `astronauts`, `spacecrafts`, `planets`, `missions`, `mission_crews`, `mission_logs`) plus 5 supporting tables for real NASA & JPL astronomical data (`nasa_apod_entries`, `nasa_asteroids`, `nasa_planetary_positions`, `nasa_exoplanets`, `nasa_sync_logs`).

SQL migrations live in `src/main/resources/db/migration/` (`V1` through `V4`) and are idempotent.

---

## 4. PostgreSQL Installation & Database Setup

### 1) Install & start PostgreSQL (13+)
- **Ubuntu / Debian**: `sudo apt-get install postgresql postgresql-contrib && sudo service postgresql start`
- **macOS**: Install [Postgres.app](https://postgresapp.com/) or `brew install postgresql@16`
- **Windows**: Install via the official PostgreSQL installer and ensure `psql` is on `PATH`.

### 2) Initialize the database
Run from the `ORBIT/` directory as a PostgreSQL superuser:

```bash
psql -U postgres -f database/setup.sql
```

This creates the `orbit` role, creates `orbit_mission_control`, applies the schema, constraints, indexes, idempotent seed data, and NASA integration tables.

### 3) Configure credentials & NASA API key
Copy `.env.example` to `.env` and set your PostgreSQL password and optional `NASA_API_KEY` (`DEMO_KEY` works for light development; APOD, JPL Horizons, JPL SBDB, and Exoplanet Archive do not require an API key):

```bash
cp .env.example .env
```

Environment variables (`ORBIT_DB_URL`, `ORBIT_DB_USERNAME`, `ORBIT_DB_PASSWORD`, `NASA_API_KEY`, `ORBIT_TIME_FORMAT`) take precedence over `.env` and `config/application.properties`. Credentials and API keys are never hard-coded or logged.

---

## 5. How to Build & Run

### Build executable package
```bash
mvn clean package
```

### Launch on Linux / macOS
```bash
./scripts/run.sh
```

### Launch on Windows
```bat
scripts\run.bat
```

### Launch via Maven JavaFX plugin
```bash
mvn javafx:run
```

---

## 6. Default Demo Credentials

| Role | Username | Password | Notes |
|---|---|---|---|
| `ADMIN` | `admin` | `Orbit@2026` | Prompts for password change on first sign-in |
| `OPERATOR` | `operator` | `Operator@2026` | Full operational CRUD |
| `VIEWER` | `viewer` | `Viewer@2026` | Read-only access |

> **Data Notice**: Planetary physical characteristics (`planets`) are approximate scientific reference values. All missions, spacecraft, astronauts, crew assignments, and logs are **fictional simulation data** and do not represent real NASA missions. Live telemetry charts are explicitly labeled as **SIMULATED**.

---

## 7. Project Structure

```text
ORBIT/
├── pom.xml
├── .env.example
├── .gitignore
├── README.md
├── database/
│   ├── setup.sql
│   └── seed.sql
├── docs/
│   ├── ARCHITECTURE.md
│   ├── DATABASE_DESIGN.md
│   ├── ERD.md
│   └── USER_GUIDE.md
├── scripts/
│   ├── run.sh
│   └── run.bat
└── src/
    ├── main/
    │   ├── java/com/orbit/
    │   │   ├── Main.java
    │   │   ├── OrbitApplication.java
    │   │   ├── config/        (AppConfig, DatabaseConfig)
    │   │   ├── db/            (Database, ConnectionHandle, MigrationRunner)
    │   │   ├── exception/     (DataAccessException, ValidationException, BusinessRuleException, AuthorizationException)
    │   │   ├── model/         (7 entities + 7 enums)
    │   │   ├── dao/           (7 DAO interfaces + jdbc/ implementations)
    │   │   ├── service/       (AuthService, MissionService, AstronautService, SpacecraftService, PlanetService, DashboardService, ReportService, ServiceRegistry)
    │   │   ├── session/       (UserSession)
    │   │   ├── ui/component/  (13 reusable JavaFX components)
    │   │   ├── controller/    (Login, MainShell, Dashboard, Mission, Astronaut, Spacecraft, Planet, Crew, MissionLog, Report, User)
    │   │   └── util/          (PasswordUtil, ValidationUtil, AlertUtil, DateUtil, AsyncRunner, ImageCatalog, FormatUtil)
    │   └── resources/
    │       ├── css/orbit.css
    │       ├── fxml/login.fxml
    │       ├── config/application.properties
    │       ├── db/migration/  (V1, V2, V3)
    │       ├── fonts/         (Inter, JetBrains Mono)
    │       └── images/        (22 NASA public-domain photographs)
    └── test/java/com/orbit/
        ├── ModelValidationTest.java
        ├── PasswordUtilTest.java
        └── OrbitIntegrationTest.java
```

---

## 8. Running Tests

Create the isolated test database once (tests enforce a safety guard requiring a `*_test` database name and never touch `orbit_mission_control`):

```bash
psql -U postgres -c "CREATE DATABASE orbit_mission_control_test OWNER orbit;"
mvn clean test
```

---

## 9. Troubleshooting

- **Cannot connect to PostgreSQL**: Verify `postgresql` is running (`pg_isready`), `database/setup.sql` has been executed, and `.env` contains valid `ORBIT_DB_USERNAME` / `ORBIT_DB_PASSWORD`.
- **JavaFX runtime error on Linux**: Ensure `libgtk-3-0`, `libgl1`, and `libxrender1` are installed. On headless servers, run under `xvfb-run`.
- **Maven Central rate limits**: If `repo.maven.apache.org` returns HTTP 429, configure Google's Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`) in `~/.m2/settings.xml`.
