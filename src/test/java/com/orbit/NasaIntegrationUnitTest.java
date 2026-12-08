package com.orbit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.config.DatabaseConfig;
import com.orbit.db.Database;
import com.orbit.db.MigrationRunner;
import com.orbit.integration.jpl.HorizonsService;
import com.orbit.integration.jpl.SbdbService;
import com.orbit.integration.nasa.ApodService;
import com.orbit.integration.nasa.ExoplanetArchiveService;
import com.orbit.integration.nasa.NasaApiClient;
import com.orbit.integration.nasa.NeoWsService;
import com.orbit.model.external.NasaApodEntry;
import com.orbit.model.external.NasaAsteroid;
import com.orbit.model.external.NasaExoplanet;
import com.orbit.model.external.NasaPlanetaryPosition;
import com.orbit.service.ServiceRegistry;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deterministic unit tests for all 5 NASA/JPL API parsers, retry/backoff,
 * HTTP 429 rate-limit handling, API key redaction, and PostgreSQL UPSERT persistence.
 */
class NasaIntegrationUnitTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesNewApodWordPressPayloadAndNormalizesImageUrl() throws Exception {
        String json = """
                [{
                  "date": "2026-12-08",
                  "title": "Carina Nebula Complex",
                  "permalink": "https://science.nasa.gov/image-article/apod-2026-12-08/",
                  "media_type": "image",
                  "explanation": "<strong>Explanation:</strong> Stars form inside <a href=\\"https://nasa.gov\\">nebulae</a>.",
                  "copyright": "<a href=\\"https://nasa.gov\\">NASA</a>, STScI",
                  "url": "https://science.nasa.gov/image-article/apod-2026-12-08/",
                  "hdurl": "https://assets.science.nasa.gov/dynamicimage/assets/science/cds/apod/Carina.jpg?w=45680&h=28406"
                }]
                """;
        NasaApodEntry entry = ApodService.parseNode(mapper.readTree(json).get(0));
        assertEquals(LocalDate.of(2026, 12, 8), entry.apodDate());
        assertEquals("Carina Nebula Complex", entry.title());
        assertEquals("Stars form inside nebulae.", entry.explanation());
        assertEquals("NASA, STScI", entry.copyright());
        assertTrue(entry.hdImageUrl().endsWith("?w=1400&fit=clip"));
    }

    @Test
    void parsesNeoWsFeedPayload() throws Exception {
        String json = """
                {
                  "near_earth_objects": {
                    "2026-12-08": [{
                      "id": "54016873",
                      "name": "(2020 QG)",
                      "is_potentially_hazardous_asteroid": true,
                      "nasa_jpl_url": "https://ssd.jpl.nasa.gov/tools/sbdb_lookup.html#/?sstr=54016873",
                      "estimated_diameter": {
                        "kilometers": { "estimated_diameter_min": 0.12, "estimated_diameter_max": 0.27 }
                      },
                      "close_approach_data": [{
                        "close_approach_date": "2026-12-08",
                        "relative_velocity": { "kilometers_per_second": "12.34" },
                        "miss_distance": { "kilometers": "3844000.5" }
                      }]
                    }]
                  }
                }
                """;
        List<NasaAsteroid> list = NeoWsService.parseFeed(mapper.readTree(json));
        assertEquals(1, list.size());
        NasaAsteroid a = list.get(0);
        assertEquals("neows:54016873", a.externalId());
        assertEquals("2020 QG", a.name());
        assertTrue(a.potentiallyHazardous());
        assertEquals(new BigDecimal("12.34"), a.relativeVelocityKps());
        assertEquals(new BigDecimal("3844000.5"), a.missDistanceKm());
    }

    @Test
    void parsesHorizonsCsvEphemeris() {
        String result = """
                $$SOE
                 2026-Dec-08 00:00, , , 10 27 17.81, +12 22 36.3, 1.1162985, -15.1188
                $$EOE
                """;
        NasaPlanetaryPosition pos = HorizonsService.parseEphemeris(
                "499", "Mars", LocalDate.of(2026, 12, 8), result, HorizonsService.ENDPOINT);
        assertEquals("499:2026-12-08", pos.externalId());
        assertEquals("10 27 17.81", pos.rightAscension());
        assertEquals("+12 22 36.3", pos.declination());
        assertTrue(pos.distanceKm().compareTo(new BigDecimal("160000000")) > 0);
        assertEquals(new BigDecimal("-15.1188"), pos.rangeRateKps());
    }

    @Test
    void parsesSbdbAndExoplanetPayloads() throws Exception {
        String sbdbJson = """
                {
                  "object": { "spkid": "20000433", "shortname": "433 Eros", "des": "433",
                              "pha": false, "orbit_class": { "name": "Amor" } },
                  "orbit": { "elements": [
                    { "name": "per", "value": "643.1" },
                    { "name": "e", "value": "0.2227" },
                    { "name": "a", "value": "1.458" }
                  ]},
                  "phys_par": [{ "name": "diameter", "value": "16.84" }]
                }
                """;
        NasaAsteroid eros = SbdbService.parseNode(mapper.readTree(sbdbJson), SbdbService.ENDPOINT);
        assertEquals("sbdb:20000433", eros.externalId());
        assertEquals("Amor", eros.orbitClass());
        assertEquals(new BigDecimal("16.84"), eros.diameterMinKm());

        String exoJson = """
                [{"pl_name":"TOI-1758 b","hostname":"TOI-1758","pl_rade":3.62,"pl_bmasse":6.9,"pl_orbper":20.7,"disc_year":2024,"discoverymethod":"Transit"}]
                """;
        List<NasaExoplanet> exos = ExoplanetArchiveService.parseResponse(mapper.readTree(exoJson));
        assertEquals(1, exos.size());
        assertEquals("TOI-1758 b", exos.get(0).planetName());
        assertEquals(2024, exos.get(0).discoveryYear());
    }

    @Test
    void retriesTransient5xxDetects429AndRedactsApiKey() {
        AtomicInteger calls = new AtomicInteger();
        NasaApiClient retryClient = new NasaApiClient((url, timeout) -> {
            if (calls.incrementAndGet() == 1) return new NasaApiClient.HttpResult(503, "busy", null);
            return new NasaApiClient.HttpResult(200, "{\"ok\":true}", null);
        }, Duration.ofSeconds(2), 2, 10);
        assertEquals("{\"ok\":true}", retryClient.getString("https://api.nasa.gov/test?api_key=SECRET123"));
        assertEquals(2, calls.get());

        NasaApiClient rateClient = new NasaApiClient(
                (url, timeout) -> new NasaApiClient.HttpResult(429, "limit", "60"),
                Duration.ofSeconds(2), 2, 10);
        NasaApiClient.ApiException ex = assertThrows(NasaApiClient.ApiException.class,
                () -> rateClient.getString("https://api.nasa.gov/neo/rest/v1/feed?api_key=MY_SUPER_SECRET_KEY"));
        assertTrue(ex.isRateLimited());
        assertFalse(ex.getMessage().contains("MY_SUPER_SECRET_KEY"), "API key must be redacted from error messages");
        assertTrue(ex.getMessage().contains("api_key=***"));
    }

    @Test
    void postgresqlUpsertPreventsDuplicatesAndPreservesOfflineCache() {
        String url = System.getenv().getOrDefault("ORBIT_TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/orbit_mission_control_test");
        String user = System.getenv().getOrDefault("ORBIT_TEST_DB_USERNAME",
                System.getenv().getOrDefault("ORBIT_DB_USERNAME", "orbit"));
        String pass = System.getenv().getOrDefault("ORBIT_TEST_DB_PASSWORD",
                System.getenv().getOrDefault("ORBIT_DB_PASSWORD", "orbit_dev_pw"));
        Database db = new Database(new DatabaseConfig(url, user, pass, 3));
        try { db.ping(); } catch (Exception e) { Assumptions.assumeTrue(false, "Test DB unavailable"); }
        new MigrationRunner(db).migrate();

        ServiceRegistry reg = new ServiceRegistry(db);
        NasaApodEntry a1 = new NasaApodEntry(0, "2026-12-08", LocalDate.of(2026, 12, 8),
                "Title v1", "Expl 1", "image", "https://example.com/1", null, "NASA", "NASA APOD", "https://example.com", null, null);
        NasaApodEntry a2 = new NasaApodEntry(0, "2026-12-08", LocalDate.of(2026, 12, 8),
                "Title v2", "Expl 2", "image", "https://example.com/2", null, "NASA", "NASA APOD", "https://example.com", null, null);

        reg.nasaApodDAO().upsert(a1);
        reg.nasaApodDAO().upsert(a2);
        NasaApodEntry loaded = reg.nasaApodDAO().findByDate(LocalDate.of(2026, 12, 8)).orElseThrow();
        assertEquals("Title v2", loaded.title());
        assertEquals(1, reg.nasaApodDAO().findRecent(10).stream()
                .filter(e -> e.externalId().equals("2026-12-08")).count());
    }
}
