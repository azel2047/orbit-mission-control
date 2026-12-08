package com.orbit.integration.nasa;

import com.orbit.config.AppConfig;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.integration.jpl.HorizonsService;
import com.orbit.integration.jpl.SbdbService;
import com.orbit.model.external.NasaSyncLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Coordinates cache-aware synchronization across all 5 NASA & JPL services.
 * Respects configured refresh intervals and degrades gracefully to PostgreSQL cache when offline.
 */
public class NasaDataSyncService {

    private static final Logger log = LoggerFactory.getLogger(NasaDataSyncService.class);

    public record SyncReport(Map<String, String> outcomes, int succeeded, int failed) {}

    private final ApodService apodService;
    private final NeoWsService neoWsService;
    private final HorizonsService horizonsService;
    private final SbdbService sbdbService;
    private final ExoplanetArchiveService exoplanetService;
    private final NasaSyncLogDAO syncLogDAO;
    private final AppConfig config;

    public NasaDataSyncService(ApodService apodService, NeoWsService neoWsService,
                               HorizonsService horizonsService, SbdbService sbdbService,
                               ExoplanetArchiveService exoplanetService, NasaSyncLogDAO syncLogDAO,
                               AppConfig config) {
        this.apodService = apodService;
        this.neoWsService = neoWsService;
        this.horizonsService = horizonsService;
        this.sbdbService = sbdbService;
        this.exoplanetService = exoplanetService;
        this.syncLogDAO = syncLogDAO;
        this.config = config;
    }

    /** Syncs services whose cache TTL has expired (or all services when {@code force} is true). */
    public SyncReport syncAll(boolean force) {
        Map<String, String> outcomes = new LinkedHashMap<>();
        int ok = 0, fail = 0;

        if (shouldSync(ApodService.SERVICE_NAME, config.syncIntervalMinutes("apod", 720), force)) {
            if (runStep(outcomes, "NASA APOD", () -> {
                var e = apodService.sync(null);
                apodService.ensureLocalImage(e);
            })) ok++; else fail++;
        } else {
            outcomes.put("NASA APOD", "Cached (fresh)");
        }

        if (shouldSync(NeoWsService.SERVICE_NAME, config.syncIntervalMinutes("neows", 180), force)) {
            if (runStep(outcomes, "NASA NeoWs", () -> neoWsService.syncFeed(LocalDate.now(), LocalDate.now().plusDays(2)))) ok++; else fail++;
        } else {
            outcomes.put("NASA NeoWs", "Cached (fresh)");
        }

        if (shouldSync(HorizonsService.SERVICE_NAME, config.syncIntervalMinutes("horizons", 360), force)) {
            if (runStep(outcomes, "JPL Horizons", () -> horizonsService.syncMajorBodies(LocalDate.now()))) ok++; else fail++;
        } else {
            outcomes.put("JPL Horizons", "Cached (fresh)");
        }

        if (shouldSync(SbdbService.SERVICE_NAME, config.syncIntervalMinutes("exoplanets", 1440), force)) {
            if (runStep(outcomes, "JPL SBDB", sbdbService::syncCuratedTargets)) ok++; else fail++;
        } else {
            outcomes.put("JPL SBDB", "Cached (fresh)");
        }

        if (shouldSync(ExoplanetArchiveService.SERVICE_NAME, config.syncIntervalMinutes("exoplanets", 1440), force)) {
            if (runStep(outcomes, "Exoplanet Archive", () -> exoplanetService.syncTopConfirmed(25))) ok++; else fail++;
        } else {
            outcomes.put("Exoplanet Archive", "Cached (fresh)");
        }

        return new SyncReport(outcomes, ok, fail);
    }

    private boolean shouldSync(String serviceName, int ttlMinutes, boolean force) {
        if (force) return true;
        Optional<NasaSyncLog> lastOk = syncLogDAO.findLatestSuccessForService(serviceName);
        if (lastOk.isEmpty() || lastOk.get().syncedAt() == null) return true;
        return Duration.between(lastOk.get().syncedAt(), LocalDateTime.now()).toMinutes() >= ttlMinutes;
    }

    private boolean runStep(Map<String, String> outcomes, String label, Runnable action) {
        try {
            action.run();
            outcomes.put(label, "Synced");
            return true;
        } catch (Exception e) {
            String msg = NasaApiClient.sanitize(e.getMessage());
            log.warn("{} sync failed (using cached data if available): {}", label, msg);
            outcomes.put(label, "Offline / Fallback (" + msg + ")");
            return false;
        }
    }
}
