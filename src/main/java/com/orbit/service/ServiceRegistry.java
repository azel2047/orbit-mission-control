package com.orbit.service;

import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionCrewDAO;
import com.orbit.dao.MissionDAO;
import com.orbit.dao.MissionLogDAO;
import com.orbit.dao.PlanetDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.dao.UserDAO;
import com.orbit.dao.jdbc.JdbcAstronautDAO;
import com.orbit.dao.jdbc.JdbcMissionCrewDAO;
import com.orbit.dao.jdbc.JdbcMissionDAO;
import com.orbit.dao.jdbc.JdbcMissionLogDAO;
import com.orbit.dao.jdbc.JdbcPlanetDAO;
import com.orbit.dao.jdbc.JdbcSpacecraftDAO;
import com.orbit.dao.jdbc.JdbcUserDAO;
import com.orbit.db.Database;

/** Composition root wiring Database, DAOs and Services. */
public final class ServiceRegistry {

    private final Database database;
    private final UserDAO userDAO;
    private final AstronautDAO astronautDAO;
    private final SpacecraftDAO spacecraftDAO;
    private final PlanetDAO planetDAO;
    private final MissionDAO missionDAO;
    private final MissionCrewDAO crewDAO;
    private final MissionLogDAO logDAO;

    private final AuthService authService;
    private final MissionService missionService;
    private final AstronautService astronautService;
    private final SpacecraftService spacecraftService;
    private final PlanetService planetService;
    private final DashboardService dashboardService;
    private final ReportService reportService;

    public ServiceRegistry(Database database) {
        this.database = database;
        this.userDAO = new JdbcUserDAO(database);
        this.astronautDAO = new JdbcAstronautDAO(database);
        this.spacecraftDAO = new JdbcSpacecraftDAO(database);
        this.planetDAO = new JdbcPlanetDAO(database);
        this.missionDAO = new JdbcMissionDAO(database);
        this.crewDAO = new JdbcMissionCrewDAO(database);
        this.logDAO = new JdbcMissionLogDAO(database);

        this.authService = new AuthService(userDAO);
        this.missionService = new MissionService(database, missionDAO, crewDAO, logDAO, astronautDAO, spacecraftDAO, planetDAO);
        this.astronautService = new AstronautService(astronautDAO, crewDAO);
        this.spacecraftService = new SpacecraftService(spacecraftDAO, missionDAO);
        this.planetService = new PlanetService(planetDAO, missionDAO);
        this.dashboardService = new DashboardService(missionDAO, astronautDAO, spacecraftDAO, planetDAO, logDAO);
        this.reportService = new ReportService(missionDAO, astronautDAO, spacecraftDAO, crewDAO, logDAO);
    }

    public Database database() { return database; }
    public UserDAO userDAO() { return userDAO; }
    public AstronautDAO astronautDAO() { return astronautDAO; }
    public SpacecraftDAO spacecraftDAO() { return spacecraftDAO; }
    public PlanetDAO planetDAO() { return planetDAO; }
    public MissionDAO missionDAO() { return missionDAO; }
    public MissionCrewDAO crewDAO() { return crewDAO; }
    public MissionLogDAO logDAO() { return logDAO; }

    public AuthService auth() { return authService; }
    public MissionService missions() { return missionService; }
    public AstronautService astronauts() { return astronautService; }
    public SpacecraftService spacecraft() { return spacecraftService; }
    public PlanetService planets() { return planetService; }
    public DashboardService dashboard() { return dashboardService; }
    public ReportService reports() { return reportService; }
}
