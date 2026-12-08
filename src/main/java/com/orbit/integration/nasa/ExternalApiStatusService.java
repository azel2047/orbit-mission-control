package com.orbit.integration.nasa;

import com.orbit.dao.external.NasaApodDAO;
import com.orbit.dao.external.NasaAsteroidDAO;
import com.orbit.dao.external.NasaExoplanetDAO;
import com.orbit.dao.external.NasaPlanetaryPositionDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.integration.jpl.HorizonsService;
import com.orbit.integration.jpl.SbdbService;
import com.orbit.model.external.ExternalApiStatus;
import com.orbit.model.external.NasaSyncLog;

import java.util.List;
import java.util.Optional;

/** Computes online/cached/rate-limited/offline health snapshots for all 5 external APIs. */
public class ExternalApiStatusService {

    private final NasaApodDAO apodDAO;
    private final NasaAsteroidDAO asteroidDAO;
    private final NasaPlanetaryPositionDAO positionDAO;
    private final NasaExoplanetDAO exoplanetDAO;
    private final NasaSyncLogDAO syncLogDAO;

    public ExternalApiStatusService(NasaApodDAO apodDAO, NasaAsteroidDAO asteroidDAO,
                                    NasaPlanetaryPositionDAO positionDAO, NasaExoplanetDAO exoplanetDAO,
                                    NasaSyncLogDAO syncLogDAO) {
        this.apodDAO = apodDAO;
        this.asteroidDAO = asteroidDAO;
        this.positionDAO = positionDAO;
        this.exoplanetDAO = exoplanetDAO;
        this.syncLogDAO = syncLogDAO;
    }

    public List<ExternalApiStatus> getAllStatuses() {
        return List.of(
                build(ApodService.SERVICE_NAME, "NASA APOD", ApodService.ENDPOINT, apodDAO.countAll()),
                build(NeoWsService.SERVICE_NAME, "NASA NeoWs", NeoWsService.BASE_URL, asteroidDAO.countAll()),
                build(HorizonsService.SERVICE_NAME, "JPL Horizons", HorizonsService.ENDPOINT, positionDAO.countAll()),
                build(SbdbService.SERVICE_NAME, "JPL SBDB", SbdbService.ENDPOINT, asteroidDAO.findSbdbBodies(50).size()),
                build(ExoplanetArchiveService.SERVICE_NAME, "Exoplanet Archive", ExoplanetArchiveService.ENDPOINT, exoplanetDAO.countAll())
        );
    }

    private ExternalApiStatus build(String serviceName, String displayName, String endpoint, int cachedCount) {
        Optional<NasaSyncLog> latest = syncLogDAO.findLatestForService(serviceName);
        Optional<NasaSyncLog> lastOk = syncLogDAO.findLatestSuccessForService(serviceName);

        String state;
        if (latest.isEmpty()) {
            state = cachedCount > 0 ? "CACHED" : "NEVER_SYNCED";
        } else {
            String st = latest.get().status();
            if ("SUCCESS".equals(st)) state = "ONLINE";
            else if ("RATE_LIMITED".equals(st)) state = "RATE_LIMITED";
            else state = cachedCount > 0 ? "CACHED" : "OFFLINE";
        }

        return new ExternalApiStatus(
                serviceName, displayName, endpoint, state,
                lastOk.map(NasaSyncLog::syncedAt).orElse(null),
                latest.map(NasaSyncLog::syncedAt).orElse(null),
                cachedCount,
                latest.filter(l -> !"SUCCESS".equals(l.status())).map(NasaSyncLog::errorMessage).orElse(null)
        );
    }
}
