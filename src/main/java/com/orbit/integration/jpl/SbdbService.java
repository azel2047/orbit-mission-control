package com.orbit.integration.jpl;

import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dao.external.NasaAsteroidDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.integration.nasa.NasaApiClient;
import com.orbit.model.external.NasaAsteroid;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** NASA JPL Small-Body Database API ({@code https://ssd-api.jpl.nasa.gov/sbdb.api}). */
public class SbdbService {

    public static final String SERVICE_NAME = "SBDB";
    public static final String ENDPOINT = "https://ssd-api.jpl.nasa.gov/sbdb.api";

    /** Curated notable asteroids & comets synced periodically without downloading the entire catalog. */
    public static final List<String> DEFAULT_TARGETS = List.of("101955", "433", "99942", "1P");

    private final NasaApiClient client;
    private final NasaAsteroidDAO asteroidDAO;
    private final NasaSyncLogDAO syncLogDAO;

    public SbdbService(NasaApiClient client, NasaAsteroidDAO asteroidDAO, NasaSyncLogDAO syncLogDAO) {
        this.client = client;
        this.asteroidDAO = asteroidDAO;
        this.syncLogDAO = syncLogDAO;
    }

    public List<NasaAsteroid> getCachedSmallBodies(int limit) {
        return asteroidDAO.findSbdbBodies(limit);
    }

    /** Looks up a specific asteroid or comet by name/designation/SPK-ID and UPSERTs into PostgreSQL. */
    public NasaAsteroid lookup(String sstr) {
        String url = ENDPOINT + "?sstr=" + URLEncoder.encode(sstr.trim(), StandardCharsets.UTF_8) + "&phys-par=1";
        JsonNode root = client.getJson(url);
        if (!root.has("object")) {
            String msg = root.path("message").asText("Small body not found: " + sstr);
            throw new NasaApiClient.ApiException(msg, 404, false, null);
        }
        NasaAsteroid parsed = parseNode(root, url);
        asteroidDAO.upsert(parsed);
        return parsed;
    }

    public List<NasaAsteroid> syncCuratedTargets() {
        long t0 = System.currentTimeMillis();
        List<NasaAsteroid> list = new ArrayList<>();
        try {
            for (String target : DEFAULT_TARGETS) {
                list.add(lookup(target));
            }
            syncLogDAO.record(SERVICE_NAME, "SUCCESS", list.size(), System.currentTimeMillis() - t0, null);
            return list;
        } catch (NasaApiClient.ApiException e) {
            syncLogDAO.record(SERVICE_NAME, e.isRateLimited() ? "RATE_LIMITED" : "FAILED", list.size(), System.currentTimeMillis() - t0, e.getMessage());
            throw e;
        } catch (Exception e) {
            syncLogDAO.record(SERVICE_NAME, "FAILED", list.size(), System.currentTimeMillis() - t0, NasaApiClient.sanitize(e.getMessage()));
            throw new NasaApiClient.ApiException("SBDB sync failed: " + e.getMessage(), 0, false, e);
        }
    }

    public static NasaAsteroid parseNode(JsonNode root, String sourceUrl) {
        JsonNode obj = root.path("object");
        String spkid = obj.path("spkid").asText(obj.path("des").asText("unknown"));
        String name = obj.path("shortname").asText(obj.path("fullname").asText(spkid));
        String des = obj.path("des").asText(null);
        String orbitClass = obj.path("orbit_class").path("name").asText(null);
        boolean pha = obj.path("pha").asBoolean(false);

        BigDecimal periodDays = null, ecc = null, smaAu = null, diamKm = null;
        for (JsonNode el : root.path("orbit").path("elements")) {
            String n = el.path("name").asText("");
            switch (n) {
                case "per" -> periodDays = dec(el.path("value"));
                case "e" -> ecc = dec(el.path("value"));
                case "a" -> smaAu = dec(el.path("value"));
            }
        }
        for (JsonNode ph : root.path("phys_par")) {
            if ("diameter".equals(ph.path("name").asText(""))) {
                diamKm = dec(ph.path("value"));
            }
        }

        return new NasaAsteroid(
                0, "sbdb:" + spkid, name, des, orbitClass,
                diamKm, diamKm, null, null, null, pha,
                periodDays, ecc, smaAu,
                "NASA JPL SBDB (ssd-api.jpl.nasa.gov)", sourceUrl, null, null);
    }

    private static BigDecimal dec(JsonNode n) {
        if (n == null || n.isMissingNode() || n.isNull()) return null;
        try { return new BigDecimal(n.asText().trim()); } catch (NumberFormatException e) { return null; }
    }
}
