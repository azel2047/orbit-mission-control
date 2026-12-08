package com.orbit.db;

import com.orbit.exception.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Minimal, dependency-free schema migration runner.
 * <p>
 * Applies the versioned scripts in {@code /db/migration} in order, each inside its own
 * transaction, and records them in {@code orbit_schema_history}. The scripts themselves are
 * idempotent, so a database initialised with {@code database/setup.sql} is also accepted.
 */
public class MigrationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigrationRunner.class);

    public static final List<String> SCRIPTS = List.of(
            "V1__initial_schema.sql",
            "V2__constraints_and_indexes.sql",
            "V3__seed_data.sql",
            "V4__nasa_integration_tables.sql");

    private final Database database;

    public MigrationRunner(Database database) {
        this.database = database;
    }

    /** @return number of scripts applied in this run */
    public int migrate() {
        return migrate(SCRIPTS);
    }

    public int migrate(List<String> scripts) {
        int applied = 0;
        try (Connection conn = database.openConnection()) {
            try (Statement st = conn.createStatement()) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS orbit_schema_history (
                            version      VARCHAR(100) PRIMARY KEY,
                            installed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                        )""");
            }
            Set<String> done = new HashSet<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT version FROM orbit_schema_history")) {
                while (rs.next()) done.add(rs.getString(1));
            }
            for (String script : scripts) {
                if (done.contains(script)) continue;
                String sql = load(script);
                conn.setAutoCommit(false);
                try (Statement st = conn.createStatement()) {
                    st.execute(sql);
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO orbit_schema_history (version) VALUES (?)")) {
                        ps.setString(1, script);
                        ps.executeUpdate();
                    }
                    conn.commit();
                    applied++;
                    log.info("Applied migration {}", script);
                } catch (SQLException e) {
                    conn.rollback();
                    throw new DataAccessException("Migration " + script + " failed: " + e.getMessage(), e);
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Migration failed: " + e.getMessage(), e);
        }
        return applied;
    }

    private static String load(String script) {
        try (InputStream in = MigrationRunner.class.getResourceAsStream("/db/migration/" + script)) {
            if (in == null) throw new DataAccessException("Missing migration script " + script);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Cannot read migration " + script, e);
        }
    }
}
