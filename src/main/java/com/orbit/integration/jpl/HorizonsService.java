package com.orbit.integration.jpl;

import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dao.external.NasaPlanetaryPositionDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.integration.nasa.NasaApiClient;
import com.orbit.model.external.NasaPlanetaryPosition;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * NASA JPL Horizons Ephemeris API ({@code https://ssd.jpl.nasa.gov/api/horizons.api}).
 * Computes real geocentric observer ephemerides (ICRF R.A./DEC, distance in AU/km, range-rate).
 */
public class HorizonsService {

    public static final String SERVICE_NAME = "HORIZONS";
    public static final String ENDPOINT = "https://ssd.jpl.nasa.gov/api/horizons.api";
    private static final BigDecimal AU_IN_KM = new BigDecimal("149597870.7");

    /** Official JPL NAIF/Horizons target identifiers for major Solar System bodies. */
    public static final Map<String, String> MAJOR_BODIES = new LinkedHashMap<>();
    static {
        MAJOR_BODIES.put("301", "Moon");
        MAJOR_BODIES.put("199", "Mercury");
        MAJOR_BODIES.put("299", "Venus");
        MAJOR_BODIES.put("499", "Mars");
        MAJOR_BODIES.put("599", "Jupiter");
        MAJOR_BODIES.put("699", "Saturn");
        MAJOR_BODIES.put("799", "Uranus");
        MAJOR_BODIES.put("899", "Neptune");
    }

    private final NasaApiClient client;
    private final NasaPlanetaryPositionDAO positionDAO;
    private final NasaSyncLogDAO syncLogDAO;

    public HorizonsService(NasaApiClient client, NasaPlanetaryPositionDAO positionDAO, NasaSyncLogDAO syncLogDAO) {
        this.client = client;
        this.positionDAO = positionDAO;
        this.syncLogDAO = syncLogDAO;
    }

    public List<NasaPlanetaryPosition> getCachedPositions() {
        return positionDAO.findLatestPerBody();
    }

    /** Computes current geocentric ephemeris for a single body on {@code date} and UPSERTs it. */
    public NasaPlanetaryPosition fetchPosition(String bodyCode, String bodyName, LocalDate date) {
        LocalDate obs = date != null ? date : LocalDate.now();
        String url = ENDPOINT
                + "?format=json"
                + "&COMMAND=" + enc("'" + bodyCode + "'")
                + "&OBJ_DATA='NO'&MAKE_EPHEM='YES'&EPHEM_TYPE='OBSERVER'"
                + "&CENTER='500@399'&CSV_FORMAT='YES'"
                + "&START_TIME=" + enc("'" + obs + "'")
                + "&STOP_TIME=" + enc("'" + obs.plusDays(1) + "'")
                + "&STEP_SIZE=" + enc("'1 d'")
                + "&QUANTITIES='1,20'";
        JsonNode root = client.getJson(url);
        String result = root.path("result").asText("");
        NasaPlanetaryPosition pos = parseEphemeris(bodyCode, bodyName, obs, result, url);
        positionDAO.upsert(pos);
        return pos;
    }

    /** Synchronizes major Solar System destinations for {@code date}. */
    public List<NasaPlanetaryPosition> syncMajorBodies(LocalDate date) {
        long t0 = System.currentTimeMillis();
        List<NasaPlanetaryPosition> results = new ArrayList<>();
        try {
            for (var entry : MAJOR_BODIES.entrySet()) {
                results.add(fetchPosition(entry.getKey(), entry.getValue(), date));
            }
            syncLogDAO.record(SERVICE_NAME, "SUCCESS", results.size(), System.currentTimeMillis() - t0, null);
            return results;
        } catch (NasaApiClient.ApiException e) {
            syncLogDAO.record(SERVICE_NAME, e.isRateLimited() ? "RATE_LIMITED" : "FAILED", results.size(), System.currentTimeMillis() - t0, e.getMessage());
            throw e;
        } catch (Exception e) {
            syncLogDAO.record(SERVICE_NAME, "FAILED", results.size(), System.currentTimeMillis() - t0, NasaApiClient.sanitize(e.getMessage()));
            throw new NasaApiClient.ApiException("Horizons sync failed: " + e.getMessage(), 0, false, e);
        }
    }

    public static NasaPlanetaryPosition parseEphemeris(String bodyCode, String bodyName, LocalDate obsDate,
                                                       String resultText, String sourceUrl) {
        int start = resultText.indexOf("$$SOE");
        int end = resultText.indexOf("$$EOE");
        if (start < 0 || end < 0 || end <= start) {
            throw new NasaApiClient.ApiException("Horizons response missing ephemeris block for " + bodyName, 200, false, null);
        }
        String block = resultText.substring(start + 5, end).trim();
        String firstLine = block.lines().map(String::trim).filter(l -> !l.isEmpty()).findFirst()
                .orElseThrow(() -> new NasaApiClient.ApiException("Empty Horizons ephemeris for " + bodyName, 200, false, null));

        String ra = null, dec = null;
        BigDecimal deltaAu = null, deldot = null;

        if (firstLine.contains(",")) {
            // CSV_FORMAT='YES': Date, solar_presence, lunar_presence, R.A., DEC, delta, deldot
            String[] parts = firstLine.split(",");
            if (parts.length >= 7) {
                ra = parts[3].trim();
                dec = parts[4].trim();
                deltaAu = dec(parts[5]);
                deldot = dec(parts[6]);
            }
        } else {
            String[] tokens = firstLine.split("\\s+");
            if (tokens.length >= 10) {
                ra = tokens[2] + " " + tokens[3] + " " + tokens[4];
                dec = tokens[5] + " " + tokens[6] + " " + tokens[7];
                deltaAu = dec(tokens[8]);
                deldot = dec(tokens[9]);
            }
        }

        BigDecimal distKm = deltaAu != null ? deltaAu.multiply(AU_IN_KM).setScale(2, RoundingMode.HALF_UP) : null;
        return new NasaPlanetaryPosition(
                0, bodyCode + ":" + obsDate, bodyCode, bodyName, obsDate,
                ra, dec, deltaAu, distKm, deldot,
                "NASA JPL Horizons (ssd.jpl.nasa.gov)", sourceUrl, null, null);
    }

    private static BigDecimal dec(String s) {
        if (s == null || s.isBlank()) return null;
        try { return new BigDecimal(s.trim()); } catch (NumberFormatException e) { return null; }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
