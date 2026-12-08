package com.orbit.integration.nasa;

import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dao.external.NasaApodDAO;
import com.orbit.dao.external.NasaSyncLogDAO;
import com.orbit.model.external.NasaApodEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

/**
 * NASA Astronomy Picture of the Day integration using the official WordPress endpoint
 * ({@code https://science.nasa.gov/wp-json/wp/v2/apod-basic}, migrated September 2026).
 */
public class ApodService {

    public static final String SERVICE_NAME = "APOD";
    public static final String ENDPOINT = "https://science.nasa.gov/wp-json/wp/v2/apod-basic";
    private static final Logger log = LoggerFactory.getLogger(ApodService.class);

    private final NasaApiClient client;
    private final NasaApodDAO apodDAO;
    private final NasaSyncLogDAO syncLogDAO;
    private final Path imageCacheDir;

    public ApodService(NasaApiClient client, NasaApodDAO apodDAO, NasaSyncLogDAO syncLogDAO) {
        this.client = client;
        this.apodDAO = apodDAO;
        this.syncLogDAO = syncLogDAO;
        this.imageCacheDir = Path.of(System.getProperty("user.home"), ".orbit", "cache", "apod");
    }

    public Optional<NasaApodEntry> getLatestCached() {
        return apodDAO.findLatest();
    }

    public Optional<NasaApodEntry> getCachedByDate(LocalDate date) {
        return apodDAO.findByDate(date);
    }

    /** Fetches latest APOD (or a specific historical date) and persists it via UPSERT. */
    public NasaApodEntry sync(LocalDate date) {
        long start = System.currentTimeMillis();
        String url = date == null
                ? ENDPOINT + "?per_page=1"
                : ENDPOINT + "?date=" + date + "&per_page=1";
        try {
            JsonNode root = client.getJson(url);
            JsonNode item = root.isArray() && !root.isEmpty() ? root.get(0) : root;
            if (item == null || item.isMissingNode() || !item.hasNonNull("title")) {
                throw new NasaApiClient.ApiException("No APOD entry returned for " + (date != null ? date : "today"), 404, false, null);
            }
            NasaApodEntry parsed = parseNode(item);
            NasaApodEntry saved = apodDAO.upsert(parsed);
            syncLogDAO.record(SERVICE_NAME, "SUCCESS", 1, System.currentTimeMillis() - start, null);
            return saved;
        } catch (NasaApiClient.ApiException e) {
            String status = e.isRateLimited() ? "RATE_LIMITED" : "FAILED";
            syncLogDAO.record(SERVICE_NAME, status, 0, System.currentTimeMillis() - start, e.getMessage());
            throw e;
        } catch (Exception e) {
            syncLogDAO.record(SERVICE_NAME, "FAILED", 0, System.currentTimeMillis() - start, NasaApiClient.sanitize(e.getMessage()));
            throw new NasaApiClient.ApiException("APOD sync failed: " + e.getMessage(), 0, false, e);
        }
    }

    public static NasaApodEntry parseNode(JsonNode item) {
        String dateStr = text(item, "date");
        LocalDate d = (dateStr != null && dateStr.length() >= 10)
                ? LocalDate.parse(dateStr.substring(0, 10))
                : LocalDate.now();
        String title = stripHtml(text(item, "title"));
        String explanation = stripHtml(text(item, "explanation"));
        if (explanation != null && explanation.startsWith("Explanation:")) {
            explanation = explanation.substring("Explanation:".length()).trim();
        }
        String mediaType = text(item, "media_type");
        String url = text(item, "url");
        String hdurl = normalizeImageUrl(text(item, "hdurl"));
        String permalink = text(item, "permalink");
        String credit = stripHtml(text(item, "copyright"));
        if (credit == null || credit.isBlank()) credit = stripHtml(text(item, "credit"));

        return new NasaApodEntry(
                0, d.toString(), d,
                title != null ? title : "Astronomy Picture of the Day",
                explanation, mediaType, url, hdurl, credit,
                "NASA APOD (science.nasa.gov)",
                permalink != null ? permalink : ENDPOINT,
                null, null);
    }

    /** Downloads and caches the APOD image locally so JavaFX never blocks or re-downloads it. */
    public Optional<Path> ensureLocalImage(NasaApodEntry entry) {
        if (entry == null || !"image".equalsIgnoreCase(entry.mediaType())) return Optional.empty();
        String rawUrl = entry.displayImageUrl();
        if (rawUrl == null || !rawUrl.startsWith("http")) return Optional.empty();
        try {
            Files.createDirectories(imageCacheDir);
            Path target = imageCacheDir.resolve(entry.externalId() + ".jpg");
            if (Files.isRegularFile(target) && Files.size(target) > 4096) {
                return Optional.of(target);
            }
            try (InputStream in = URI.create(rawUrl).toURL().openStream()) {
                Files.write(target, in.readAllBytes());
            }
            return Optional.of(target);
        } catch (Exception e) {
            log.debug("Could not cache APOD image locally: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Caps absurdly large dynamicimage dimensions (e.g. w=45680) to 1400px for crisp desktop loading. */
    private static String normalizeImageUrl(String url) {
        if (url == null) return null;
        if (url.contains("assets.science.nasa.gov/dynamicimage")) {
            int q = url.indexOf('?');
            String base = q >= 0 ? url.substring(0, q) : url;
            return base + "?w=1400&fit=clip";
        }
        return url;
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    static String stripHtml(String html) {
        if (html == null) return null;
        return html.replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#8217;", "’")
                .replace("&#8220;", "“")
                .replace("&#8221;", "”")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("\\s+([.,;:!?])", "$1")
                .trim();
    }
}
