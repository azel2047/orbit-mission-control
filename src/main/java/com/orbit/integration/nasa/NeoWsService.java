package com.orbit.integration.nasa;

import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.config.AppConfig;
import com.orbit.dao.external.NasaAsteroidDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.model.external.NasaAsteroid;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** NASA Near-Earth Object Web Service ({@code https://api.nasa.gov/neo/rest/v1/feed}). */
public class NeoWsService {

    public static final String SERVICE_NAME = "NEOWS";
    public static final String BASE_URL = "https://api.nasa.gov/neo/rest/v1/feed";

    private final NasaApiClient client;
    private final NasaAsteroidDAO asteroidDAO;
    private final NasaSyncLogDAO syncLogDAO;
    private final String apiKey;

    public NeoWsService(NasaApiClient client, NasaAsteroidDAO asteroidDAO, NasaSyncLogDAO syncLogDAO, AppConfig config) {
        this(client, asteroidDAO, syncLogDAO, config.nasaApiKey());
    }

    public NeoWsService(NasaApiClient client, NasaAsteroidDAO asteroidDAO, NasaSyncLogDAO syncLogDAO, String apiKey) {
        this.client = client;
        this.asteroidDAO = asteroidDAO;
        this.syncLogDAO = syncLogDAO;
        this.apiKey = (apiKey == null || apiKey.isBlank()) ? "DEMO_KEY" : apiKey;
    }

    public List<NasaAsteroid> getCachedApproaches(int limit) {
        return asteroidDAO.findUpcomingApproaches(limit);
    }

    /** Syncs Near-Earth Asteroid close approaches for [startDate, endDate] (clamped to NASA's 7-day window). */
    public List<NasaAsteroid> syncFeed(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate != null ? startDate : LocalDate.now();
        LocalDate end = endDate != null ? endDate : start.plusDays(2);
        if (end.isAfter(start.plusDays(7))) end = start.plusDays(7);
        if (end.isBefore(start)) end = start;

        long t0 = System.currentTimeMillis();
        String url = BASE_URL + "?start_date=" + start + "&end_date=" + end + "&api_key=" + apiKey;
        try {
            JsonNode root = client.getJson(url);
            List<NasaAsteroid> parsed = parseFeed(root);
            for (NasaAsteroid a : parsed) asteroidDAO.upsert(a);
            syncLogDAO.record(SERVICE_NAME, "SUCCESS", parsed.size(), System.currentTimeMillis() - t0, null);
            return parsed;
        } catch (NasaApiClient.ApiException e) {
            String status = e.isRateLimited() ? "RATE_LIMITED" : "FAILED";
            syncLogDAO.record(SERVICE_NAME, status, 0, System.currentTimeMillis() - t0, e.getMessage());
            throw e;
        } catch (Exception e) {
            syncLogDAO.record(SERVICE_NAME, "FAILED", 0, System.currentTimeMillis() - t0, NasaApiClient.sanitize(e.getMessage()));
            throw new NasaApiClient.ApiException("NeoWs sync failed: " + e.getMessage(), 0, false, e);
        }
    }

    public static List<NasaAsteroid> parseFeed(JsonNode root) {
        List<NasaAsteroid> list = new ArrayList<>();
        JsonNode neoByDate = root.path("near_earth_objects");
        if (!neoByDate.isObject()) return list;

        Iterator<Map.Entry<String, JsonNode>> fields = neoByDate.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            LocalDate fallbackDate = LocalDate.parse(entry.getKey());
            for (JsonNode obj : entry.getValue()) {
                String id = obj.path("id").asText();
                String name = obj.path("name").asText("Unknown NEO").replace("(", "").replace(")", "").trim();
                boolean pha = obj.path("is_potentially_hazardous_asteroid").asBoolean(false);
                JsonNode kmNode = obj.path("estimated_diameter").path("kilometers");
                BigDecimal dMin = dec(kmNode.path("estimated_diameter_min"));
                BigDecimal dMax = dec(kmNode.path("estimated_diameter_max"));

                JsonNode approach = obj.path("close_approach_data").isArray() && !obj.path("close_approach_data").isEmpty()
                        ? obj.path("close_approach_data").get(0) : null;
                LocalDate appDate = fallbackDate;
                BigDecimal relVel = null;
                BigDecimal missKm = null;
                if (approach != null) {
                    String ds = approach.path("close_approach_date").asText(null);
                    if (ds != null && ds.length() >= 10) appDate = LocalDate.parse(ds.substring(0, 10));
                    relVel = dec(approach.path("relative_velocity").path("kilometers_per_second"));
                    missKm = dec(approach.path("miss_distance").path("kilometers"));
                }
                String jplUrl = obj.path("nasa_jpl_url").asText(BASE_URL);
                list.add(new NasaAsteroid(
                        0, "neows:" + id, name, id, null,
                        dMin, dMax, relVel, missKm, appDate, pha,
                        null, null, null,
                        "NASA NeoWs (api.nasa.gov)", jplUrl, null, null));
            }
        }
        return list;
    }

    private static BigDecimal dec(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return null;
        String s = n.asText();
        if (s == null || s.isBlank()) return null;
        try { return new BigDecimal(s.trim()); } catch (NumberFormatException e) { return null; }
    }
}
