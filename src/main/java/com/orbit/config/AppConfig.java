package com.orbit.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Application configuration.
 * <p>
 * Resolution order (first match wins):
 * <ol>
 *     <li>Environment variable, e.g. {@code ORBIT_DB_URL} for key {@code orbit.db.url}</li>
 *     <li>JVM system property ({@code -Dorbit.db.url=...})</li>
 *     <li>{@code .env} file in the working directory (KEY=VALUE, env-style names)</li>
 *     <li>{@code ./config/application.properties} in the working directory</li>
 *     <li>Bundled classpath {@code /config/application.properties} (defaults, no secrets)</li>
 * </ol>
 * Credentials are never hard-coded: they must come from the environment, {@code .env}
 * or an external properties file.
 */
public final class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);
    private static volatile AppConfig instance;

    private final Properties defaults = new Properties();
    private final Properties external = new Properties();
    private final Properties dotEnv = new Properties();
    private final Map<String, String> env;

    AppConfig(Map<String, String> env, Path workingDir) {
        this.env = env;
        try (InputStream in = AppConfig.class.getResourceAsStream("/config/application.properties")) {
            if (in != null) {
                defaults.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            log.warn("Could not read bundled application.properties", e);
        }
        Path ext = workingDir.resolve("config").resolve("application.properties");
        if (Files.isRegularFile(ext)) {
            try (Reader r = Files.newBufferedReader(ext, StandardCharsets.UTF_8)) {
                external.load(r);
                log.info("Loaded external configuration from {}", ext.toAbsolutePath());
            } catch (IOException e) {
                log.warn("Could not read {}", ext, e);
            }
        }
        Path envFile = workingDir.resolve(".env");
        if (Files.isRegularFile(envFile)) {
            try {
                for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                    String l = line.trim();
                    if (l.isEmpty() || l.startsWith("#") || !l.contains("=")) continue;
                    int i = l.indexOf('=');
                    String k = l.substring(0, i).trim();
                    String v = l.substring(i + 1).trim();
                    if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
                        v = v.substring(1, v.length() - 1);
                    }
                    dotEnv.setProperty(k, v);
                }
                log.info("Loaded .env from {}", envFile.toAbsolutePath());
            } catch (IOException e) {
                log.warn("Could not read {}", envFile, e);
            }
        }
    }

    public static AppConfig get() {
        if (instance == null) {
            synchronized (AppConfig.class) {
                if (instance == null) {
                    instance = new AppConfig(System.getenv(), Path.of(System.getProperty("user.dir")));
                }
            }
        }
        return instance;
    }

    /** Converts {@code orbit.db.url} into {@code ORBIT_DB_URL}. */
    static String envName(String key) {
        return key.toUpperCase(Locale.ROOT).replace('.', '_').replace('-', '_');
    }

    public Optional<String> find(String key) {
        String envKey = envName(key);
        String v = env.get(envKey);
        if (isBlank(v)) v = System.getProperty(key);
        if (isBlank(v)) v = dotEnv.getProperty(envKey);
        if (isBlank(v)) v = external.getProperty(key);
        if (isBlank(v)) v = defaults.getProperty(key);
        return isBlank(v) ? Optional.empty() : Optional.of(v.trim());
    }

    public String get(String key, String fallback) {
        return find(key).orElse(fallback);
    }

    public boolean getBoolean(String key, boolean fallback) {
        return find(key).map(Boolean::parseBoolean).orElse(fallback);
    }

    public int getInt(String key, int fallback) {
        return find(key).map(s -> {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                return fallback;
            }
        }).orElse(fallback);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    // ---- typed accessors -------------------------------------------------

    public String appName() {
        return get("orbit.app.name", "ORBIT");
    }

    /** {@code true} for 24-hour clock (default), {@code false} for 12-hour. */
    public boolean use24HourClock() {
        return !"12h".equalsIgnoreCase(get("orbit.time.format", "24h"));
    }

    public boolean autoMigrate() {
        return getBoolean("orbit.db.migrate", true);
    }

    /** Reads NASA_API_KEY from environment/.env, falling back to DEMO_KEY for development. */
    public String nasaApiKey() {
        return find("nasa.api.key").orElse("DEMO_KEY");
    }

    public int apiTimeoutSeconds() {
        return getInt("orbit.api.timeout-seconds", 12);
    }

    public int syncIntervalMinutes(String serviceKey, int defaultMinutes) {
        return getInt("orbit.sync." + serviceKey + "-minutes", defaultMinutes);
    }
}
