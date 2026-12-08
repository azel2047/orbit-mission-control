package com.orbit.integration.nasa;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * Shared HTTP client for NASA & JPL public APIs.
 * Supports configurable timeouts, exponential backoff retries, HTTP 429 rate-limit detection,
 * and automatic redaction of {@code api_key} query parameters in logs and error messages.
 */
public class NasaApiClient {

    private static final Logger log = LoggerFactory.getLogger(NasaApiClient.class);
    private static final Pattern API_KEY_PATTERN = Pattern.compile("(api_key=)[^&\\s]+", Pattern.CASE_INSENSITIVE);

    /** Injectable transport so unit tests can mock HTTP responses deterministically. */
    @FunctionalInterface
    public interface HttpTransport {
        HttpResult get(String url, Duration timeout) throws IOException, InterruptedException;
    }

    public record HttpResult(int statusCode, String body, String retryAfterHeader) {}

    public static class ApiException extends RuntimeException {
        private final int statusCode;
        private final boolean rateLimited;

        public ApiException(String message, int statusCode, boolean rateLimited, Throwable cause) {
            super(sanitize(message), cause);
            this.statusCode = statusCode;
            this.rateLimited = rateLimited;
        }

        public int statusCode() { return statusCode; }
        public boolean isRateLimited() { return rateLimited; }
    }

    private final HttpTransport transport;
    private final ObjectMapper mapper;
    private final Duration timeout;
    private final int maxRetries;
    private final long initialBackoffMs;

    public NasaApiClient(int timeoutSeconds) {
        this(defaultTransport(timeoutSeconds), Duration.ofSeconds(Math.max(3, timeoutSeconds)), 2, 400);
    }

    public NasaApiClient(HttpTransport transport, Duration timeout, int maxRetries, long initialBackoffMs) {
        this.transport = transport;
        this.timeout = timeout;
        this.maxRetries = maxRetries;
        this.initialBackoffMs = initialBackoffMs;
        this.mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    private static HttpTransport defaultTransport(int timeoutSeconds) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds)))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return (url, timeout) -> {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("Accept", "application/json")
                    .header("User-Agent", "ORBIT-MissionControl/1.1 (JavaFX Desktop)")
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            return new HttpResult(resp.statusCode(), resp.body(),
                    resp.headers().firstValue("Retry-After").orElse(null));
        };
    }

    public ObjectMapper mapper() {
        return mapper;
    }

    /** Executes GET with exponential backoff on transient network/5xx errors; fails fast on 429/4xx. */
    public String getString(String url) {
        String safeUrl = sanitize(url);
        long backoff = initialBackoffMs;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                HttpResult res = transport.get(url, timeout);
                int code = res.statusCode();
                if (code >= 200 && code < 300) {
                    return res.body();
                }
                if (code == 429) {
                    throw new ApiException("Rate limited (HTTP 429) by " + safeUrl, 429, true, null);
                }
                if (code >= 400 && code < 500) {
                    throw new ApiException("Client error HTTP " + code + " from " + safeUrl, code, false, null);
                }
                if (attempt == maxRetries) {
                    throw new ApiException("Server error HTTP " + code + " from " + safeUrl, code, false, null);
                }
                log.warn("Transient HTTP {} from {} (attempt {}/{}), retrying in {}ms", code, safeUrl, attempt + 1, maxRetries + 1, backoff);
            } catch (ApiException e) {
                throw e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiException("Request interrupted for " + safeUrl, 0, false, e);
            } catch (Exception e) {
                if (attempt == maxRetries) {
                    throw new ApiException("Network error contacting " + safeUrl + ": " + e.getMessage(), 0, false, e);
                }
                log.warn("Network error for {} (attempt {}/{}), retrying in {}ms: {}", safeUrl, attempt + 1, maxRetries + 1, backoff, sanitize(e.getMessage()));
            }
            sleepQuietly(backoff);
            backoff *= 2;
        }
        throw new ApiException("Exhausted retries for " + safeUrl, 0, false, null);
    }

    public JsonNode getJson(String url) {
        String body = getString(url);
        try {
            return mapper.readTree(body);
        } catch (IOException e) {
            throw new ApiException("Invalid JSON response from " + sanitize(url), 200, false, e);
        }
    }

    /** Redacts any api_key value so secrets never appear in logs or UI messages. */
    public static String sanitize(String text) {
        if (text == null) return "";
        return API_KEY_PATTERN.matcher(text).replaceAll("$1***");
    }

    private static void sleepQuietly(long ms) {
        if (ms <= 0) return;
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
