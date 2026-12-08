package com.orbit.integration.nasa;

import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dao.external.NasaExoplanetDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.model.external.NasaExoplanet;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** NASA Exoplanet Archive TAP service ({@code https://exoplanetarchive.ipac.caltech.edu/TAP/sync}). */
public class ExoplanetArchiveService {

    public static final String SERVICE_NAME = "EXOPLANETS";
    public static final String ENDPOINT = "https://exoplanetarchive.ipac.caltech.edu/TAP/sync";

    private final NasaApiClient client;
    private final NasaExoplanetDAO exoplanetDAO;
    private final NasaSyncLogDAO syncLogDAO;

    public ExoplanetArchiveService(NasaApiClient client, NasaExoplanetDAO exoplanetDAO, NasaSyncLogDAO syncLogDAO) {
        this.client = client;
        this.exoplanetDAO = exoplanetDAO;
        this.syncLogDAO = syncLogDAO;
    }

    public List<NasaExoplanet> getCached(int limit) {
        return exoplanetDAO.findRecent(limit);
    }

    /** Executes a bounded ADQL query (top 25 confirmed exoplanets) and UPSERTs into PostgreSQL. */
    public List<NasaExoplanet> syncTopConfirmed(int limit) {
        int cap = Math.max(5, Math.min(limit, 50));
        long t0 = System.currentTimeMillis();
        String adql = "select top " + cap
                + " pl_name,hostname,pl_rade,pl_bmasse,pl_orbper,disc_year,discoverymethod"
                + " from pscomppars where pl_rade is not null order by disc_year desc";
        String url = ENDPOINT + "?query=" + URLEncoder.encode(adql, StandardCharsets.UTF_8) + "&format=json";
        try {
            JsonNode root = client.getJson(url);
            List<NasaExoplanet> parsed = parseResponse(root);
            for (NasaExoplanet e : parsed) exoplanetDAO.upsert(e);
            syncLogDAO.record(SERVICE_NAME, "SUCCESS", parsed.size(), System.currentTimeMillis() - t0, null);
            return parsed;
        } catch (NasaApiClient.ApiException e) {
            syncLogDAO.record(SERVICE_NAME, e.isRateLimited() ? "RATE_LIMITED" : "FAILED", 0, System.currentTimeMillis() - t0, e.getMessage());
            throw e;
        } catch (Exception e) {
            syncLogDAO.record(SERVICE_NAME, "FAILED", 0, System.currentTimeMillis() - t0, NasaApiClient.sanitize(e.getMessage()));
            throw new NasaApiClient.ApiException("Exoplanet Archive sync failed: " + e.getMessage(), 0, false, e);
        }
    }

    public static List<NasaExoplanet> parseResponse(JsonNode root) {
        List<NasaExoplanet> list = new ArrayList<>();
        if (!root.isArray()) return list;
        for (JsonNode n : root) {
            String name = n.path("pl_name").asText(null);
            if (name == null || name.isBlank()) continue;
            list.add(new NasaExoplanet(
                    0, name, name,
                    n.path("hostname").asText(null),
                    dec(n.path("pl_rade")),
                    dec(n.path("pl_bmasse")),
                    dec(n.path("pl_orbper")),
                    n.hasNonNull("disc_year") ? n.path("disc_year").asInt() : null,
                    n.path("discoverymethod").asText(null),
                    "NASA Exoplanet Archive (Caltech/IPAC)",
                    "https://exoplanetarchive.ipac.caltech.edu/overview/" + URLEncoder.encode(name, StandardCharsets.UTF_8),
                    null, null));
        }
        return list;
    }

    private static BigDecimal dec(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return null;
        try { return new BigDecimal(n.asText().trim()); } catch (NumberFormatException e) { return null; }
    }
}
