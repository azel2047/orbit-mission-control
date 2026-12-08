# ORBIT — Software Architecture

## Layered Architecture (MVC + DAO + Service)

```text
JavaFX Views & Controllers (com.orbit.controller, com.orbit.ui.component, /fxml, /css)
        │  calls asynchronously via AsyncRunner (JavaFX Task)
        ▼
Service Layer (com.orbit.service)
  - AuthService, MissionService, AstronautService, SpacecraftService,
    PlanetService, DashboardService, ReportService
  - Enforces RBAC (UserSession) and all 12 business rules
  - Coordinates multi-table transactions via Database.inTransaction()
        │
        ▼
DAO Layer (com.orbit.dao + com.orbit.dao.jdbc)
  - 7 explicit DAO interfaces and PostgreSQL JDBC implementations
  - PreparedStatement, ResultSet, try-with-resources, SQLSTATE translation
        │
        ▼
PostgreSQL (orbit_mission_control)
```

## Key Design Decisions

- **No ORM / No WebView**: Pure Java 21 + JavaFX 21 + explicit JDBC DAOs.
- **Thread-bound Transactions**: `Database.acquire()` returns a `ConnectionHandle` that joins the active `ThreadLocal<Connection>` when inside `Database.inTransaction(...)`, keeping DAO signatures clean while guaranteeing atomic commits and rollbacks.
- **Non-blocking UI**: Database queries and CSV exports run on a daemon thread pool through `AsyncRunner` (`javafx.concurrent.Task`) so the JavaFX Application Thread never stalls.
- **Configuration Without Secrets**: `AppConfig` resolves values in order: Environment Variables → JVM System Properties → `.env` → `./config/application.properties` → bundled non-secret defaults.
- **Offline Bundled Assets**: High-resolution NASA public-domain imagery (`src/main/resources/images/`) and Inter / JetBrains Mono fonts (`src/main/resources/fonts/`) are packaged inside the JAR—no external network requests at runtime.
