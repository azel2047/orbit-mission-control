package com.orbit.service;

import com.orbit.config.AppConfig;
import com.orbit.dao.AstronautDAO;
import com.orbit.dao.MissionCrewDAO;
import com.orbit.dao.MissionDAO;
import com.orbit.dao.MissionLogDAO;
import com.orbit.dao.PlanetDAO;
import com.orbit.dao.SpacecraftDAO;
import com.orbit.dao.UserDAO;
import com.orbit.dao.external.NasaApodDAO;
import com.orbit.dao.external.NasaAsteroidDAO;
import com.orbit.dao.external.NasaExoplanetDAO;
import com.orbit.dao.external.NasaPlanetaryPositionDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.dao.jdbc.JdbcAstronautDAO;
import com.orbit.dao.jdbc.JdbcMissionCrewDAO;
import com.orbit.dao.jdbc.JdbcMissionDAO;
import com.orbit.dao.jdbc.JdbcMissionLogDAO;
import com.orbit.dao.jdbc.JdbcPlanetDAO;
import com.orbit.dao.jdbc.JdbcSpacecraftDAO;
import com.orbit.dao.jdbc.JdbcUserDAO;
import com.orbit.db.Database;
import com.orbit.integration.jpl.HorizonsService;
import com.orbit.integration.jpl.SbdbService;
import com.orbit.integration.nasa.ApodService;
import com.orbit.integration.nasa.ExoplanetArchiveService;
import com.orbit.integration.nasa.ExternalApiStatusService;
import com.orbit.integration.nasa.NasaApiClient;
import com.orbit.integration.nasa.NasaDataSyncService;
import com.orbit.integration.nasa.NeoWsService;

/** Composition root wiring Database, DAOs, Core Services, and NASA/JPL Integration Services. */
public final class ServiceRegistry {

    private final Database database;
    private final UserDAO userDAO;
    private final AstronautDAO astronautDAO;
    private final SpacecraftDAO spacecraftDAO;
    private final PlanetDAO planetDAO;
    private final MissionDAO missionDAO;
    private final MissionCrewDAO crewDAO;
    private final MissionLogDAO logDAO;

    private final NasaApodDAO nasaApodDAO;
    private final NasaAsteroidDAO nasaAsteroidDAO;
    private final NasaPlanetaryPositionDAO nasaPositionDAO;
    private final NasaExoplanetDAO nasaExoplanetDAO;
    private final NasaSyncLogDAO nasaSyncLogDAO;

    private final AuthService authService;
    private final MissionService missionService;
    private final AstronautService astronautService;
    private final SpacecraftService spacecraftService;
    private final PlanetService planetService;
    private final DashboardService dashboardService;
    private final ReportService reportService;

    private final NasaApiClient nasaApiClient;
    private final ApodService apodService;
    private final NeoWsService neoWsService;
    private final HorizonsService horizonsService;
    private final SbdbService sbdbService;
    private final ExoplanetArchiveService exoplanetService;
    private final ExternalApiStatusService externalApiStatusService;
    private final NasaDataSyncService nasaDataSyncService;

    public ServiceRegistry(Database database) {
        this(database, AppConfig.get());
    }

    public ServiceRegistry(Database database, AppConfig config) {
        this.database = database;
        this.userDAO = new JdbcUserDAO(database);
        this.astronautDAO = new JdbcAstronautDAO(database);
        this.spacecraftDAO = new JdbcSpacecraftDAO(database);
        this.planetDAO = new JdbcPlanetDAO(database);
        this.missionDAO = new JdbcMissionDAO(database);
        this.crewDAO = new JdbcMissionCrewDAO(database);
        this.logDAO = new JdbcMissionLogDAO(database);

        this.nasaApodDAO = new NasaApodDAO(database);
        this.nasaAsteroidDAO = new NasaAsteroidDAO(database);
        this.nasaPositionDAO = new NasaPlanetaryPositionDAO(database);
        this.nasaExoplanetDAO = new NasaExoplanetDAO(database);
        this.nasaSyncLogDAO = new NasaSyncLogDAO(database);

        this.authService = new AuthService(userDAO);
        this.missionService = new MissionService(database, missionDAO, crewDAO, logDAO, astronautDAO, spacecraftDAO, planetDAO);
        this.astronautService = new AstronautService(astronautDAO, crewDAO);
        this.spacecraftService = new SpacecraftService(spacecraftDAO, missionDAO);
        this.planetService = new PlanetService(planetDAO, missionDAO);
        this.dashboardService = new DashboardService(missionDAO, astronautDAO, spacecraftDAO, planetDAO, logDAO);
        this.reportService = new ReportService(missionDAO, astronautDAO, spacecraftDAO, crewDAO, logDAO);

        this.nasaApiClient = new NasaApiClient(config.apiTimeoutSeconds());
        this.apodService = new ApodService(nasaApiClient, nasaApodDAO, nasaSyncLogDAO);
        this.neoWsService = new NeoWsService(nasaApiClient, nasaAsteroidDAO, nasaSyncLogDAO, config);
        this.horizonsService = new HorizonsService(nasaApiClient, nasaPositionDAO, nasaSyncLogDAO);
        this.sbdbService = new SbdbService(nasaApiClient, nasaAsteroidDAO, nasaSyncLogDAO);
        this.exoplanetService = new ExoplanetArchiveService(nasaApiClient, nasaExoplanetDAO, nasaSyncLogDAO);
        this.externalApiStatusService = new ExternalApiStatusService(
                nasaApodDAO, nasaAsteroidDAO, nasaPositionDAO, nasaExoplanetDAO, nasaSyncLogDAO);
        this.nasaDataSyncService = new NasaDataSyncService(
                apodService, neoWsService, horizonsService, sbdbService, exoplanetService, nasaSyncLogDAO, config);
    }

    public Database database() { return database; }
    public UserDAO userDAO() { return userDAO; }
    public AstronautDAO astronautDAO() { return astronautDAO; }
    public SpacecraftDAO spacecraftDAO() { return spacecraftDAO; }
    public PlanetDAO planetDAO() { return planetDAO; }
    public MissionDAO missionDAO() { return missionDAO; }
    public MissionCrewDAO crewDAO() { return crewDAO; }
    public MissionLogDAO logDAO() { return logDAO; }

    public NasaApodDAO nasaApodDAO() { return nasaApodDAO; }
    public NasaAsteroidDAO nasaAsteroidDAO() { return nasaAsteroidDAO; }
    public NasaPlanetaryPositionDAO nasaPositionDAO() { return nasaPositionDAO; }
    public NasaExoplanetDAO nasaExoplanetDAO() { return nasaExoplanetDAO; }
    public NasaSyncLogDAO nasaSyncLogDAO() { return nasaSyncLogDAO; }

    public AuthService auth() { return authService; }
    public MissionService missions() { return missionService; }
    public AstronautService astronauts() { return astronautService; }
    public SpacecraftService spacecraft() { return spacecraftService; }
    public PlanetService planets() { return planetService; }
    public DashboardService dashboard() { return dashboardService; }
    public ReportService reports() { return reportService; }

    public ApodService apod() { return apodService; }
    public NeoWsService neoWs() { return neoWsService; }
    public HorizonsService horizons() { return horizonsService; }
    public SbdbService sbdb() { return sbdbService; }
    public ExoplanetArchiveService exoplanets() { return exoplanetService; }
    public ExternalApiStatusService apiStatus() { return externalApiStatusService; }
    public NasaDataSyncService nasaSync() { return nasaDataSyncService; }
}
