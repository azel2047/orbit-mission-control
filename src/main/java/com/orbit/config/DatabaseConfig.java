package com.orbit.config;

import com.orbit.exception.DataAccessException;

/**
 * Immutable PostgreSQL connection settings.
 * Values are read from {@link AppConfig}; nothing is hard-coded.
 */
public record DatabaseConfig(String url, String username, String password, int loginTimeoutSeconds) {

    public static DatabaseConfig fromAppConfig(AppConfig cfg) {
        String url = cfg.get("orbit.db.url", "jdbc:postgresql://localhost:5432/orbit_mission_control");
        String user = cfg.find("orbit.db.username").orElseThrow(() ->
                new DataAccessException("Database username is not configured. Set ORBIT_DB_USERNAME (see .env.example)."));
        String pass = cfg.find("orbit.db.password").orElse("");
        int timeout = cfg.getInt("orbit.db.login-timeout", 5);
        return new DatabaseConfig(url, user, pass, timeout);
    }

    /** Database name parsed from the JDBC URL (used for safety checks in tests). */
    public String databaseName() {
        String u = url;
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        return u.substring(u.lastIndexOf('/') + 1);
    }

    @Override
    public String toString() {
        return "DatabaseConfig[url=" + url + ", username=" + username + ", password=***]";
    }
}
