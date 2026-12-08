# ORBIT — User Guide

## Signing In

Launch ORBIT and sign in with your directory credentials. Default demo accounts (created by `V3__seed_data.sql`):

| Role | Username | Password | Capabilities |
|---|---|---|---|
| **ADMIN** | `admin` | `Orbit@2026` | Full access across all modules + User Management. Prompts for password change on first login. |
| **OPERATOR** | `operator` | `Operator@2026` | Create, edit, and delete missions, astronauts, spacecraft, planets, crew assignments, and mission logs. |
| **VIEWER** | `viewer` | `Viewer@2026` | Read-only access to all operational modules and reports. Write actions are disabled in both UI and Service layer. |

## Navigation

Use the top navigation bar:
- **Overview**: Cinematic mission control dashboard with featured `LIVE NOW` mission, `NEXT LAUNCH` countdown, central mission hero, live PostgreSQL KPIs, `ACTIVE MISSIONS`, `IMAGE OF THE DAY`, `EXPLORE` destination counts, `LIVE TELEMETRY` (explicitly marked `SIMULATED`), and recent logs.
- **Missions**: Full mission table with search, status/destination/date filters, sorting, pagination, editorial detail drawer, status transitions, and **Crew Assignment** sub-tab.
- **Fleet**: **Spacecraft Fleet** visual catalog + **Astronaut Corps** directory with profiles, medical status, availability, and mission history.
- **Explore**: **Planetary Exploration** catalog distinguishing scientific reference specs from simulated ORBIT missions.
- **Live**: Chronological **Mission Activity Timeline** with `INFO`, `WARNING`, `CRITICAL`, and `SUCCESS` severity badges and log entry creation.
- **Reports**: Mission status distribution, spacecraft utilization, astronaut participation charts, CSV exports, and (for `ADMIN`) **User Management**.

## Clock Format & Account Menu

Click your username button in the top-right corner to toggle between **24-hour** (default) and **12-hour** time display, change your password, or sign out.
