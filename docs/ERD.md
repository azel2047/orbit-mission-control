# ORBIT — Entity Relationship Diagram

```mermaid
erDiagram
    USERS {
        bigserial user_id PK
        varchar username UK
        varchar password
        varchar full_name
        varchar email UK
        varchar role
        boolean is_active
        boolean must_change_password
        timestamp created_at
    }

    ASTRONAUTS {
        bigserial astronaut_id PK
        varchar full_name
        varchar nationality
        varchar gender
        date date_of_birth
        varchar specialization
        integer experience_years
        varchar medical_status
        varchar status
        timestamp created_at
    }

    SPACECRAFTS {
        bigserial spacecraft_id PK
        varchar spacecraft_name UK
        varchar model
        varchar manufacturer
        integer capacity
        numeric fuel_capacity
        integer launch_count
        varchar operational_status
        text description
        timestamp created_at
    }

    PLANETS {
        bigserial planet_id PK
        varchar planet_name UK
        varchar planet_type
        numeric distance_from_earth
        numeric gravity
        numeric diameter
        text atmosphere
        text description
        varchar exploration_status
    }

    MISSIONS {
        bigserial mission_id PK
        varchar mission_code UK
        varchar mission_name
        bigint spacecraft_id FK
        bigint planet_id FK
        bigint created_by FK
        varchar mission_type
        date launch_date
        date return_date
        varchar mission_status
        varchar priority
        text objectives
        numeric budget
        timestamp created_at
        timestamp updated_at
    }

    MISSION_CREWS {
        bigserial crew_id PK
        bigint mission_id FK
        bigint astronaut_id FK
        varchar crew_role
        timestamp assigned_at
    }

    MISSION_LOGS {
        bigserial log_id PK
        bigint mission_id FK
        bigint created_by FK
        timestamp log_date
        varchar log_type
        varchar severity
        varchar title
        text description
    }

    USERS ||--o{ MISSIONS : "creates"
    USERS ||--o{ MISSION_LOGS : "authors"
    SPACECRAFTS ||--o{ MISSIONS : "assigned_to"
    PLANETS ||--o{ MISSIONS : "destination_for"
    MISSIONS ||--o{ MISSION_CREWS : "has_crew"
    ASTRONAUTS ||--o{ MISSION_CREWS : "assigned_as"
    MISSIONS ||--o{ MISSION_LOGS : "records"
```

## Relationship Summary

- **`users` 1:N `missions`** (`missions.created_by → users.user_id`, `ON DELETE SET NULL`): tracks which operator or administrator created each mission.
- **`users` 1:N `mission_logs`** (`mission_logs.created_by → users.user_id`, `ON DELETE SET NULL`): attributes every operational log entry to its author.
- **`spacecrafts` 1:N `missions`** (`missions.spacecraft_id → spacecrafts.spacecraft_id`, `ON DELETE RESTRICT`): links missions to their assigned vehicle (nullable for early concept missions). Vehicles referenced by missions cannot be deleted.
- **`planets` 1:N `missions`** (`missions.planet_id → planets.planet_id`, `ON DELETE RESTRICT`): every mission requires a valid destination; destinations targeted by missions cannot be deleted.
- **`missions` 1:N `mission_crews`** (`mission_crews.mission_id → missions.mission_id`, `ON DELETE CASCADE`) and **`astronauts` 1:N `mission_crews`** (`mission_crews.astronaut_id → astronauts.astronaut_id`, `ON DELETE RESTRICT`): `mission_crews` resolves the many-to-many relationship between astronauts and missions, with a `UNIQUE (mission_id, astronaut_id)` constraint preventing duplicate assignments.
- **`missions` 1:N `mission_logs`** (`mission_logs.mission_id → missions.mission_id`, `ON DELETE CASCADE`): operational events always belong to a mission.
